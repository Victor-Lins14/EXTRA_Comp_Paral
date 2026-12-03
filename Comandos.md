# Comandos de Compilação e Execução

Todos os comandos abaixo devem ser executados na raiz do repositório (`EXTRA_Comp_Paral/`).

---

## 1. Compilar todos os arquivos Java

```bash
javac -cp jocl-2.0.4/jocl-2.0.4.jar -d out src/SerialCPU.java src/ParallelCPU.java src/ParallelGPU.java src/Main.java
```

---

## 2. Execução avulsa (demonstração rápida em sala)

Roda os três métodos (`SerialCPU`, `ParallelCPU` e `ParallelGPU`) uma vez para o arquivo e a palavra informados:

### Windows (PowerShell / CMD)

**Dracula (`the` → 8.104 ocorrências):**
```powershell
java --enable-native-access=ALL-UNNAMED -cp "out;jocl-2.0.4/jocl-2.0.4.jar" Main Amostras/Dracula-165307.txt the
```

**Moby Dick (`the` → 14.727 ocorrências):**
```powershell
java --enable-native-access=ALL-UNNAMED -cp "out;jocl-2.0.4/jocl-2.0.4.jar" Main Amostras/MobyDick-217452.txt the
```

**Dom Quixote (`the` → 188 ocorrências):**
```powershell
java --enable-native-access=ALL-UNNAMED -cp "out;jocl-2.0.4/jocl-2.0.4.jar" Main Amostras/DonQuixote-388208.txt the
```

**Dom Quixote com acentuação UTF-8 (`también` → 234 ocorrências):**
```powershell
java --enable-native-access=ALL-UNNAMED -cp "out;jocl-2.0.4/jocl-2.0.4.jar" Main Amostras/DonQuixote-388208.txt también
```

### Linux / macOS

```bash
java --enable-native-access=ALL-UNNAMED -cp "out:jocl-2.0.4/jocl-2.0.4.jar" Main Amostras/Dracula-165307.txt the
java --enable-native-access=ALL-UNNAMED -cp "out:jocl-2.0.4/jocl-2.0.4.jar" Main Amostras/MobyDick-217452.txt the
java --enable-native-access=ALL-UNNAMED -cp "out:jocl-2.0.4/jocl-2.0.4.jar" Main Amostras/DonQuixote-388208.txt the
java --enable-native-access=ALL-UNNAMED -cp "out:jocl-2.0.4/jocl-2.0.4.jar" Main Amostras/DonQuixote-388208.txt también
```

---

## 3. Executar a bateria completa de testes (gera/atualiza `resultados.csv`)

Executa 1 rodada de aquecimento + 3 execuções medidas para os 3 arquivos, variando threads na CPU (`1, 2, 4, 8, 16`) e testando a GPU:

### Windows (PowerShell / CMD)
```powershell
java --enable-native-access=ALL-UNNAMED -cp "out;jocl-2.0.4/jocl-2.0.4.jar" Main
```

### Linux / macOS
```bash
java --enable-native-access=ALL-UNNAMED -cp "out:jocl-2.0.4/jocl-2.0.4.jar" Main
```

---

## 4. Observações e Gráficos (Opcional)

- **Sobre `--enable-native-access=ALL-UNNAMED`:** essa flag serve apenas para evitar avisos de acesso nativo do JNI (usado pelo `jocl-2.0.4.jar`) no **Java 24+**. Em JDKs 17–23 ela pode ser removida.
- **Abrir o notebook de gráficos no Jupyter:**
  ```bash
  jupyter notebook graficos.ipynb
  ```
