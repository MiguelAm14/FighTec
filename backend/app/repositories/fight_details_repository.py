"""Colección `fight_details` de MongoDB (contrato §7; NOSQL-02, NOSQL-04).

De los errores de MongoDB solo se conserva el tipo: el mensaje puede incluir el host.
"""

from typing import Any, NamedTuple

from pymongo import ASCENDING, IndexModel
from pymongo.asynchronous.database import AsyncDatabase
from pymongo.errors import DuplicateKeyError, PyMongoError

COLLECTION = "fight_details"


class FightDetailsUnavailableError(Exception):
    """MongoDB no respondió. El mensaje es solo el tipo del error original."""


class StatsRow(NamedTuple):
    """Sumas del pipeline; promedios y winRate se calculan en el service."""

    total_fights: int
    wins: int
    punches: int
    kicks: int
    specials: int
    blocks: int
    duration_sec: int
    favorite_character_id: int | None


EMPTY_STATS = StatsRow(0, 0, 0, 0, 0, 0, 0, None)

SUMMED_FIELDS = ("punches", "kicks", "specials", "blocks", "durationSec")


def stats_pipeline(user_id: int) -> list[dict[str, Any]]:
    return [
        {"$match": {"userId": user_id}},
        {
            "$facet": {
                "totals": [
                    {
                        "$group": {
                            "_id": None,
                            "totalFights": {"$sum": 1},
                            "wins": {"$sum": {"$cond": ["$playerWon", 1, 0]}},
                            **{field: {"$sum": f"${field}"} for field in SUMMED_FIELDS},
                        }
                    }
                ],
                # Personaje más usado; con empate, el de menor id.
                "favorite": [
                    {"$group": {"_id": "$playerCharId", "uses": {"$sum": 1}}},
                    {"$sort": {"uses": -1, "_id": 1}},
                    {"$limit": 1},
                ],
            }
        },
    ]


class MongoFightDetailsRepository:
    def __init__(self, database: AsyncDatabase[dict[str, Any]]) -> None:
        self._collection = database[COLLECTION]
        self._indexes_ready = False

    async def insert(self, document: dict[str, Any]) -> None:
        """Inserta el detalle; un `fightId` repetido se ignora (índice único)."""
        try:
            if not self._indexes_ready:
                # En la primera escritura y no al arrancar: con Mongo caído, el arranque no espera.
                await self._collection.create_indexes(
                    [IndexModel([("fightId", ASCENDING)], unique=True), IndexModel([("userId", ASCENDING)])]
                )
                self._indexes_ready = True
            await self._collection.insert_one(dict(document))  # copia: insert_one agrega `_id`
        except DuplicateKeyError:
            return
        except PyMongoError as error:
            raise FightDetailsUnavailableError(type(error).__name__) from None

    async def user_stats(self, user_id: int) -> StatsRow:
        try:
            cursor = await self._collection.aggregate(stats_pipeline(user_id))
            [result] = await cursor.to_list()
        except PyMongoError as error:
            raise FightDetailsUnavailableError(type(error).__name__) from None
        if not result["totals"]:
            return EMPTY_STATS
        totals = result["totals"][0]
        favorite = result["favorite"][0]["_id"] if result["favorite"] else None
        return StatsRow(
            total_fights=totals["totalFights"],
            wins=totals["wins"],
            punches=totals["punches"],
            kicks=totals["kicks"],
            specials=totals["specials"],
            blocks=totals["blocks"],
            duration_sec=totals["durationSec"],
            favorite_character_id=favorite,
        )
