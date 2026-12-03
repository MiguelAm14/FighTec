# <área>-<NNN> · <Título de la funcionalidad>

| Campo | Valor |
|---|---|
| **Estado** | Borrador |
| **Etiqueta** | `<TAG>` |
| **Responsable** | Persona X |
| **Revisor** | Persona Y |
| **Rama** | `feature/<slug>` |
| **Rúbrica** | Criterio(s) que cubre, p. ej. "API Cloud & Swagger (15)" |
| **Relacionado** | `API_CONTRACT.md` §…, otras specs |

## 1. Contexto
Qué problema resuelve y por qué ahora. Dos a cinco líneas.

## 2. Alcance
**Incluye**
- …

**No incluye** (se hará en otra spec o queda fuera del proyecto)
- …

## 3. Requisitos
Cada requisito es verificable y tiene un ID.

| ID | Requisito |
|---|---|
| `<TAG>-01` | El sistema debe … |
| `<TAG>-02` | … |

## 4. Diseño
Endpoints, modelos, pantallas, archivos que se crean o modifican y decisiones técnicas con su razón. Incluir fragmentos de JSON o diagramas solo si ayudan.

## 5. Criterios de aceptación
Formato *Dado / Cuando / Entonces*. Cada criterio indica qué requisito(s) prueba.

- **CA-1** (`<TAG>-01`): **Dado** … **cuando** … **entonces** …
- **CA-2** (`<TAG>-02`): …

## 6. Seguridad y no funcionales
Secretos, validación, permisos, rendimiento, manejo de errores.

## 7. Plan de pruebas
| Prueba | Tipo | Criterio que valida |
|---|---|---|
| `test_…` | unitaria / integración / manual | CA-1 |

## 8. Tareas
- [ ] …
- [ ] Pruebas en verde
- [ ] Entrada en `docs/PROMPTS.md`
- [ ] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
Se llena al terminar: desviaciones respecto a la spec y por qué, pendientes.

## 10. Historial de revisiones
Cada revisión que cambie la spec suma una fila. Así queda registrado qué se corrigió y quién lo pidió.

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | AAAA-MM-DD | Persona X | Borrador inicial. |
