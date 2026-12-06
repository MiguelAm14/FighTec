# ops-002 · Limpieza del repositorio

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.3) |
| **Etiqueta** | `GIT` |
| **Responsable** | Persona 2 |
| **Revisor** | Persona 1 |
| **Rama** | `docs/handoff-implementation` (la misma de `be-008`) |
| **Rúbrica** | Git (15) |
| **Relacionado** | `FighTec.pdf` (Persona C, punto 2) · `docs/FighTec_SpecDriven.md` §4 y §5 · `docs/PLAN.md` 2.1 |

## 1. Contexto
La protección de `main` (PR, 1 aprobación y CI obligatorio) ya está activa. Faltan dos cosas que pide el PDF o la guía del equipo: la carpeta `.idea/` sigue versionada (13 archivos de configuración de Android Studio de quien la subió), y `FighTec_SpecDriven.md` menciona un `CLAUDE.md` con las reglas de trabajo que no existe.

## 2. Alcance
**Incluye**
- Sacar `.idea/` del repositorio y del control de versiones.
- Crear `CLAUDE.md` con las reglas de trabajo con IA.

**No incluye**
- Cambiar la protección de `main` (ya cumple).
- Reescribir el historial de Git.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `GIT-01` | `.idea/` deja de estar versionada (`git rm -r --cached .idea`); los archivos siguen en la máquina de cada quien. |
| `GIT-02` | `.gitignore` ignora `/.idea/` completa, en lugar de la lista actual de archivos sueltos de `.idea`. |
| `GIT-03` | Existe `CLAUDE.md` en la raíz con las reglas de `FighTec_SpecDriven.md` §5: discutir dudas antes de tocar código, primero la spec y luego el código, una rama por funcionalidad, commits pequeños en inglés con *Conventional Commits* y la etiqueta del requisito, avisar de cambios incompatibles con el contrato, nunca pegar secretos, y documentos en español. |
| `GIT-04` | `FighTec_SpecDriven.md` §5 enlaza a `CLAUDE.md`. |

## 4. Diseño

**Archivos**
```
.gitignore                    # mod: /.idea/ en lugar de las rutas sueltas
.idea/                        # se quita del repositorio (no de los discos)
CLAUDE.md                     # nuevo
docs/FighTec_SpecDriven.md    # mod: enlace a CLAUDE.md
```

**Pasos**
```bash
git switch docs/backend-handoff && git pull
git rm -r --cached .idea
# editar .gitignore: borrar las líneas /.idea/… y agregar /.idea/
git commit -m "chore(git): stop tracking .idea and ignore it [GIT-01][GIT-02]"
# crear CLAUDE.md y enlazarlo
git commit -m "docs: add CLAUDE.md with the team's AI rules [GIT-03][GIT-04]"
```

**Decisión:** `CLAUDE.md` es corto (una página) y remite a `FighTec_SpecDriven.md` para el detalle. Quien use Cursor o Copilot puede copiarlo a `.cursorrules` o `.github/copilot-instructions.md`.

## 5. Criterios de aceptación
- **CA-1** (`GIT-01`, `GIT-02`): **Dado** el PR fusionado, **cuando** se ejecuta `git ls-files .idea`, **entonces** no lista nada. **Dado** que Android Studio modifica `.idea/`, **entonces** `git status` no muestra cambios.
- **CA-2**: **Dado** el PR fusionado, **cuando** otra persona hace `git pull` y abre el proyecto en Android Studio, **entonces** el proyecto abre y compila (Android Studio regenera lo que falte en `.idea/`).
- **CA-3** (`GIT-03`, `GIT-04`): **Dado** el repositorio, **entonces** `CLAUDE.md` existe en la raíz con las reglas de `GIT-03` y la guía lo enlaza.

## 6. Seguridad y no funcionales
- `git rm --cached` no borra los archivos locales de nadie.
- Al hacer `git pull`, Git puede borrar `.idea/` en las máquinas de los demás si no tenían cambios locales; Android Studio la vuelve a crear al abrir el proyecto (CA-2).

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| `git ls-files .idea` y `git status` tras abrir Android Studio | manual | CA-1 |
| `git pull` y abrir el proyecto en otra máquina | manual | CA-2 |
| Revisión del PR | revisión | CA-3 |

## 8. Tareas
- [x] Spec aprobada (PR #17)
- [x] Quitar `.idea/` y ajustar `.gitignore` (`GIT-01`, `GIT-02`)
- [x] `CLAUDE.md` y enlace (`GIT-03`, `GIT-04`)
- [x] Entrada en `docs/PROMPTS.md`
- [x] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
1. `git rm -r --cached .idea` sacó los 13 archivos del control de versiones; siguen en el disco. `.gitignore` quedó con una sola línea, `/.idea/`.
2. `CLAUDE.md` cabe en una página y enlaza a la guía, al contrato, al índice de specs y a `PROMPTS.md`. La guía (§5) lo enlaza.
3. **Pendiente:** CA-1 y CA-2 se comprueban al fusionar y hacer `git pull` en otra máquina. Quien no tenga cambios locales en `.idea/` puede ver que Git la borra; Android Studio la regenera al abrir el proyecto.
4. Esto va en `docs/handoff-implementation`: el PR #17 se fusionó antes de implementarlo.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-05 | Persona 2 y Persona 1 (con Claude Code) | Borrador inicial. |
| v0.2 | 2026-12-06 | Persona 2 y Persona 1 (con Claude Code) | Pasa a la rama y al PR de `be-008`, para reducir el número de PRs. Los requisitos no cambian. |
| v0.3 | 2026-12-06 | Persona 2 (con Claude Code) | Implementada. |
