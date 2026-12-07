# Protocollo di Collaudo Dinamico con Sub-Agent — LibGdxLevelEditor (Agentic Testing & Visual QA)

## 1. Premessa
In **LibGdxLevelEditor** (sviluppato in **Java / LibGDX + OpenGL/GLFW + Dear ImGui**), una build Gradle verde non garantisce la correttezza visiva della UI né l'assenza di bug interattivi ImGui.
Il collaudo si basa quindi sul **collaudo dinamico autonomo affidato a un Sub-Agent QA specializzato (`dynamic-qa-tester`)** con `Model: "inherit"`, che avvia realmente l'applicazione desktop, esegue azioni mirate, cattura il framebuffer OpenGL reale e ispeziona visivamente gli screenshot prima di rilasciare il `PASS`.

---

## 2. Separazione delle Fasi: Label `antigravity` vs Label `live-tester`

- **Fase 1 (`antigravity`)**: Diagnosi, implementazione e compilazione (`./gradlew compileJava :lwjgl3:compileJava`), commit e push sul branch della feature/PR.
- **Fase 2 (`live-tester`)**: Collaudo interattivo e ispezione visiva affidati al Sub-Agent QA (`invoke_subagent`, `TypeName: "dynamic-qa-tester"`, `Model: "inherit"`).

---

## 3. Cattura Framebuffer OpenGL (`QaCaptureHelper`)
- **Hotkey manuale (`F12`)**: salva uno screenshot PNG del framebuffer OpenGL corrente in `C:\Users\Paolo\Pictures\Agent\`.
- **Modalità QA (`-Dqa.actions="..."`)**: esegue sequenze mirate di test e salva gli screenshot PNG reali (inclusi Dear ImGui e viewport OpenGL) in `C:\Users\Paolo\Pictures\Agent\`.

---

## 4. Report Integrale e Screenshot su GitHub (Branch `qa-artifacts`)

> **REGOLA INDEROGABILE:** Il report restituito da `dynamic-qa-tester` deve essere pubblicato **integralmente senza riassunti** nella relativa Issue GitHub tramite:
> `gh issue comment <id> --body-file <file.md>`

- Gli screenshot certificati vengono caricati sul branch isolato **`qa-artifacts`** (`issues/<id>/<file>.png`) per non sporcare `main` o i branch di codice.
- Nel commento della Issue vanno inclusi i link Markdown `![<descrizione>](https://github.com/paolo9688/LibGdxLevelEditor/blob/qa-artifacts/issues/<id>/<file>.png?raw=true)` così le immagini sono visibili direttamente nella Issue.
