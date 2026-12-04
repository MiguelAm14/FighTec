"""Conexión con RabbitMQ: colas, publicación y consumidor (QUEUE-01 a QUEUE-04, QUEUE-06, QUEUE-08).

- La conexión se abre en segundo plano: la app arranca aunque RabbitMQ no responda, y aio-pika
  reintenta cada 5 s (también la primera vez) y recupera canal, colas y consumidor.
- `publish()` nunca lanza: devuelve False si el mensaje no quedó confirmado en la cola.
- El consumidor recibe del service "ack", "retry" o "dead" y lo traduce para RabbitMQ.

De los errores se registra solo el tipo: los mensajes de aio-pika incluyen el host del broker.
"""

import asyncio
import logging
from collections.abc import Awaitable, Callable
from functools import partial
from typing import Literal

from aio_pika import DeliveryMode, Message, RobustConnection
from aio_pika.abc import AbstractIncomingMessage, AbstractRobustChannel
from yarl import URL

logger = logging.getLogger(__name__)

QUEUE = "fight_results"
RECONNECT_INTERVAL_SECONDS = 5
RETRY_DELAY_MS = 5000
PUBLISH_TIMEOUT_SECONDS = 2.0
PREFETCH = 10

Outcome = Literal["ack", "retry", "dead"]
MessageHandler = Callable[[bytes], Awaitable[Outcome]]

# Los registros de aio-pika y aiormq incluyen el host y el mensaje de cada error.
for _library in ("aio_pika", "aiormq"):
    logging.getLogger(_library).setLevel(logging.CRITICAL)


class RabbitBroker:
    def __init__(
        self,
        url: str,
        *,
        queue: str = QUEUE,
        retry_delay_ms: int = RETRY_DELAY_MS,
        publish_timeout: float = PUBLISH_TIMEOUT_SECONDS,
    ) -> None:
        self._url = url
        self.queue = queue
        self.dead_letter_queue = f"{queue}.dlq"
        self.retry_queue = f"{queue}.retry"
        self._retry_delay_ms = retry_delay_ms
        self._publish_timeout = publish_timeout
        self._connection: RobustConnection | None = None
        self._channel: AbstractRobustChannel | None = None
        self._task: asyncio.Task[None] | None = None

    @property
    def is_ready(self) -> bool:
        """Conectado, con las colas declaradas y el consumidor activo."""
        return self._channel is not None and not self._channel.is_closed

    async def start(self, handler: MessageHandler) -> None:
        """No bloquea: la conexión y el consumidor se preparan en segundo plano."""
        self._connection = RobustConnection(
            URL(self._url), fail_fast=False, reconnect_interval=RECONNECT_INTERVAL_SECONDS
        )
        self._task = asyncio.create_task(self._run(self._connection, handler), name="rabbitmq-setup")

    async def _run(self, connection: RobustConnection, handler: MessageHandler) -> None:
        try:
            await connection.connect(timeout=RECONNECT_INTERVAL_SECONDS)  # espera hasta conectar
            channel = await connection.channel(publisher_confirms=True, on_return_raises=True)
            await channel.set_qos(prefetch_count=PREFETCH)
            await channel.declare_queue(self.dead_letter_queue, durable=True)
            # Los mensajes de la cola de reintentos vuelven al final de la cola principal tras el TTL.
            await channel.declare_queue(
                self.retry_queue,
                durable=True,
                arguments={
                    "x-message-ttl": self._retry_delay_ms,
                    "x-dead-letter-exchange": "",
                    "x-dead-letter-routing-key": self.queue,
                },
            )
            queue = await channel.declare_queue(
                self.queue,
                durable=True,
                arguments={"x-dead-letter-exchange": "", "x-dead-letter-routing-key": self.dead_letter_queue},
            )
            await queue.consume(partial(self._on_message, handler))
            self._channel = channel
            connection.reconnect_callbacks.add(lambda *_: logger.info("RabbitMQ reconectado"))
            logger.info("RabbitMQ conectado; consumidor de %s activo", self.queue)
        except asyncio.CancelledError:
            raise
        except Exception as error:
            logger.error("No se pudo preparar RabbitMQ (%s)", type(error).__name__)

    def _message(self, body: bytes, message_id: str | None) -> Message:
        return Message(
            body,
            delivery_mode=DeliveryMode.PERSISTENT,
            content_type="application/json",
            message_id=message_id,
        )

    async def publish(self, body: bytes, message_id: str) -> bool:
        """True solo si el broker confirmó el mensaje en la cola (QUEUE-02, QUEUE-03)."""
        channel = self._channel
        if channel is None or channel.is_closed:
            return False
        try:
            await asyncio.wait_for(
                channel.default_exchange.publish(
                    self._message(body, message_id), routing_key=self.queue, mandatory=True
                ),
                timeout=self._publish_timeout,
            )
            return True
        except Exception as error:  # sin conexión, sin confirmación a tiempo o mensaje devuelto
            logger.warning("Pelea no publicada en RabbitMQ (%s)", type(error).__name__)
            return False

    async def _on_message(self, handler: MessageHandler, message: AbstractIncomingMessage) -> None:
        try:
            outcome = await handler(message.body)
        except Exception as error:  # el handler no debería lanzar; por si acaso, a la DLQ
            logger.error("Error inesperado en el consumidor (%s)", type(error).__name__)
            outcome = "dead"
        try:
            if outcome == "ack":
                await message.ack()
            elif outcome == "retry":
                await self._send_to_retry(message)
            else:
                await message.reject(requeue=False)  # va a la DLQ
        except Exception as error:
            # Canal caído: RabbitMQ volverá a entregar el mensaje sin confirmar.
            logger.warning("No se pudo confirmar el mensaje (%s)", type(error).__name__)

    async def _send_to_retry(self, message: AbstractIncomingMessage) -> None:
        channel = self._channel
        try:
            if channel is None:
                raise ConnectionError("rabbitmq")
            await channel.default_exchange.publish(
                self._message(message.body, message.message_id), routing_key=self.retry_queue, mandatory=True
            )
        except Exception as error:
            logger.warning("No se pudo mover el mensaje a reintentos (%s)", type(error).__name__)
            await message.nack(requeue=True)
            return
        await message.ack()

    async def check(self) -> None:
        """Check de salud: lanza si no hay conexión abierta (QUEUE-08)."""
        connection = self._connection
        if connection is None or connection.is_closed or not connection.connected.is_set():
            raise ConnectionError("rabbitmq")

    async def close(self) -> None:
        """Cierra el consumidor y la conexión, aunque nunca haya llegado a conectarse."""
        if self._task is not None:
            self._task.cancel()
            await asyncio.gather(self._task, return_exceptions=True)
            self._task = None
        if self._connection is not None:
            await self._connection.close()
            self._connection = None
        self._channel = None
