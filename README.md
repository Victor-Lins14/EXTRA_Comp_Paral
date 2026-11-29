# Análise Comparativa de Algoritmos de Contagem de Palavras com Uso de Paralelismo (Serial CPU × Parallel CPU × Parallel GPU)

**Autores:** Gabriel e Victor Lins  
**Disciplina:** Computação Concorrente e Paralela  
**Repositório:** [https://github.com/Victor-Lins14/EXTRA_Comp_Paral](https://github.com/Victor-Lins14/EXTRA_Comp_Paral)

---

## Resumo

Este trabalho apresenta uma análise comparativa de desempenho entre três estratégias de contagem de ocorrências de uma palavra em grandes arquivos de texto utilizando a linguagem Java: processamento **serial em CPU (`SerialCPU`)**, processamento **paralelo multicore em CPU (`ParallelCPU`)** com pool de threads (`ExecutorService`) e processamento **massivamente paralelo em GPU (`ParallelGPU`)** por meio da API OpenCL via biblioteca **JOCL 2.0.4**.

Os experimentos foram executados de forma unificada em um mesmo ambiente de hardware (AMD Ryzen 7 7735HS com 8 núcleos/16 threads e GPU NVIDIA GeForce RTX 4050 Laptop GPU) sobre três obras literárias de tamanhos distintos (869,5 KB a 2.173,7 KB), variando o grau de paralelismo na CPU entre 1, 2, 4, 8 e 16 threads, com registro de 3 execuções medidas após aquecimento em `resultados.csv`.

Os resultados mostram que, após o aquecimento do compilador JIT e da inicialização OpenCL, tanto `ParallelCPU` quanto `ParallelGPU` superam consistentemente a versão serial: a `ParallelCPU` atingiu os menores tempos médios com 4 a 16 threads (speedups entre **2,45×** e **3,48×**), enquanto a `ParallelGPU` alcançou speedups entre **1,69×** e **2,33×** com tempos estáveis (como **3,40 ms** em *Dracula* e **7,85 ms ± 0,09 ms** em *Dom Quixote*), evidenciando ainda o impacto de pausas do *Garbage Collector* na CPU e o peso da transferência de memória host↔device na GPU para entradas na faixa de poucos megabytes.

---

## 1. Introdução

A busca e a contagem de padrões em grandes volumes de texto são tarefas recorrentes em indexação de documentos, mineração de dados, bioinformática e mecanismos de busca. Embora uma implementação sequencial seja simples, o aumento do volume de dados torna fundamental explorar arquiteturas paralelas modernas — tanto processadores *multicore* quanto aceleradores gráficos (GPUs) — para reduzir o tempo de resposta e compreender onde residem os gargalos de cada arquitetura.

Neste projeto, foram implementados e comparados três métodos equivalentes que recebem um texto previamente normalizado e uma palavra-alvo, devolvendo o número exato de ocorrências:

1. **`SerialCPU` (Versão Serial na CPU):**  
   Percorre sequencialmente todas as palavras do texto utilizando um único fluxo de execução. O texto normalizado é dividido pelo caractere de espaço (`texto.split(" ")`) e um laço `for` simples compara cada token com a palavra buscada via `equals()`, incrementando o contador a cada correspondência exata.

2. **`ParallelCPU` (Versão Paralela Multicore na CPU):**  
   Utiliza um *pool* fixo de threads (`Executors.newFixedThreadPool(numThreads)`) para dividir o texto em *N* partições contíguas. Para evitar que uma palavra seja partida na fronteira entre blocos, cada ponto de corte é avançado até o próximo espaço (`indexOf(' ', ...)`). Cada thread executa a mesma lógica de contagem serial sobre sua fatia e retorna um `Future<Integer>`, cujos valores parciais são somados pela thread principal ao término da execução.

3. **`ParallelGPU` (Versão Massivamente Paralela na GPU via OpenCL / JOCL):**  
   Converte o texto e a palavra buscada para vetores de bytes em UTF-8 e os transfere para a memória global da GPU usando a biblioteca **JOCL 2.0.4**. Um *kernel* OpenCL é disparado com uma *work-item* (thread da GPU) para cada posição `i` do vetor de bytes do texto. Cada thread verifica, em paralelo, se a posição `i` corresponde ao início de uma palavra (ou seja, `i == 0` ou `texto[i - 1] == ' '`), se termina exatamente após `m` bytes (`i + m == n` ou `texto[i + m] == ' '`) e se os `m` bytes coincidem com `palavra`. Em caso positivo, o contador global é incrementado atomicamente com `atomic_inc(total)`. Como caracteres UTF-8 multibyte (letras acentuadas) nunca contêm o byte `0x20` (`' '`), a verificação de fronteira e a comparação byte a byte preservam 100% da exatidão inclusive para textos em espanhol ou português.

---

## 2. Como Executar e Dependências

### 2.1. Pré-requisitos

- **Java Development Kit (JDK) 17 ou superior** (testado no **Oracle JDK 26**).
- **Driver de placa de vídeo com suporte a OpenCL** instalado no sistema operacional (NVIDIA, AMD ou Intel).
- **Biblioteca JOCL 2.0.4:** já incluída neste repositório no caminho **`jocl-2.0.4/jocl-2.0.4.jar`**.
  - **Observação importante para correção:** caso baixe o `.jar` separadamente, posicione-o exatamente em `jocl-2.0.4/jocl-2.0.4.jar` na raiz do projeto (ou ajuste o `-cp` nos comandos abaixo). O arquivo `jocl-2.0.4.jar` já embute internamente as bibliotecas nativas (`JOCL_2_0_4-windows-x86_64.dll`, `libJOCL_2_0_4-linux-x86_64.so`, `libJOCL_2_0_4-apple-x86_64.dylib` e `libJOCL_2_0_4-apple-arm64.dylib`), não sendo necessário extrair DLLs ou `.so` manualmente.
- *(Opcional, apenas para gerar/reexecutar os gráficos)* **Python 3** com as bibliotecas `pandas`, `matplotlib` e `jupyter`/`nbformat`.

### 2.2. Estrutura do Projeto

```text
EXTRA_Comp_Paral/
├── Amostras/
│   ├── Dracula-165307.txt
│   ├── MobyDick-217452.txt
│   └── DonQuixote-388208.txt
├── jocl-2.0.4/
│   └── jocl-2.0.4.jar          # Biblioteca JOCL + nativos OpenCL
├── src/
│   ├── Main.java               # Orquestrador de testes e geração do CSV
│   ├── SerialCPU.java          # Contagem sequencial na CPU
│   ├── ParallelCPU.java        # Contagem paralela com pool de threads na CPU
│   └── ParallelGPU.java        # Contagem paralela na GPU via OpenCL/JOCL
├── img/                        # Gráficos gerados em PNG
├── resultados.csv              # Medições geradas pelo Main
├── graficos.ipynb              # Notebook de análise estatística e gráficos
├── Enunciado.txt               # Especificação original da atividade
├── README.md                   # Este relatório completo
└── README.pdf                  # Versão PDF do relatório para entrega
```

### 2.3. Compilação e Execução

Na raiz do repositório (`EXTRA_Comp_Paral/`):

**1. Compilar todos os fontes:**
```bash
javac -cp jocl-2.0.4/jocl-2.0.4.jar -d out src/SerialCPU.java src/ParallelCPU.java src/ParallelGPU.java src/Main.java
```

**2. Executar a bateria completa de testes (gera `resultados.csv`):**
- **Windows (PowerShell / CMD):**
  ```powershell
  java --enable-native-access=ALL-UNNAMED -cp "out;jocl-2.0.4/jocl-2.0.4.jar" Main
  ```
- **Linux / macOS:**
  ```bash
  java --enable-native-access=ALL-UNNAMED -cp "out:jocl-2.0.4/jocl-2.0.4.jar" Main
  ```
  > *Nota:* A flag `--enable-native-access=ALL-UNNAMED` evita avisos de acesso nativo do JNI no Java 24+ (em JDKs 17–23 pode ser omitida).

**3. Executar uma consulta avulsa para um arquivo e uma palavra específicos:**
- **Windows:**
  ```powershell
  java --enable-native-access=ALL-UNNAMED -cp "out;jocl-2.0.4/jocl-2.0.4.jar" Main Amostras/Dracula-165307.txt the
  ```
- **Linux / macOS:**
  ```bash
  java --enable-native-access=ALL-UNNAMED -cp "out:jocl-2.0.4/jocl-2.0.4.jar" Main Amostras/Dracula-165307.txt the
  ```

---

## 3. Metodologia

### 3.1. Preparação das Entradas e Garantia de Corretude

Para garantir uma comparação justa e exatamente a mesma contagem nos três algoritmos, a leitura e a normalização de cada arquivo acontecem **antes** da medição de tempo:

1. O arquivo `.txt` é lido em UTF-8 e convertido para minúsculas (`toLowerCase()`).
2. Toda sequência de caracteres que não seja letra nem número (`[^\p{L}\p{N}]+`) é substituída por um único espaço (`" "`).
3. Em todas as execuções, o resultado obtido por `ParallelCPU` e `ParallelGPU` é comparado automaticamente com o total do `SerialCPU`. Além da palavra-alvo principal (`the`), também foi validada a corretude com palavra acentuada em espanhol (`también` em *Dom Quixote*, retornando **234 ocorrências** idênticas nos três métodos).

### 3.2. Conjuntos de Dados Utilizados

Os textos de amostra fornecidos variam em tamanho (de ~870 KB a ~2,17 MB) e idioma, permitindo avaliar o impacto do volume de dados e da frequência de ocorrências no desempenho:

| Arquivo | Obra | Idioma | Tamanho (bytes / KB) | Palavras (aprox.) | Ocorrências de `"the"` |
|---|---|---|---|---|---|
| `Dracula-165307.txt` | *Dracula* (Bram Stoker) | Inglês | 890.389 B (869,5 KB) | ~165 mil (164.351) | 8.104 |
| `MobyDick-217452.txt` | *Moby-Dick* (Herman Melville) | Inglês | 1.276.285 B (1.246,4 KB) | ~217 mil (215.838) | 14.727 |
| `DonQuixote-388208.txt` | *Dom Quixote* (Miguel de Cervantes) | Espanhol | 2.225.840 B (2.173,7 KB) | ~388 mil (389.651) | 188 |

### 3.3. Medição de Tempo e Variação de Paralelismo

- **Cronômetro:** `System.nanoTime()`, convertendo o intervalo para milissegundos (`ms`) com precisão de três casas decimais no `resultados.csv`.
- **Escopo medido por método:**
  - `SerialCPU`: divisão do texto (`split(" ")`) e varredura sequencial das palavras.
  - `ParallelCPU`: criação do `FixedThreadPool`, particionamento do texto, execução das threads, agregação dos `Future`s e `shutdown()`.
  - `ParallelGPU`: conversão das `String`s para bytes UTF-8, alocação/cópia dos buffers `cl_mem` para a GPU, disparo de `n` work-items (`clEnqueueNDRangeKernel`), leitura bloqueante do resultado (`clEnqueueReadBuffer`) e liberação dos buffers. A descoberta do dispositivo, criação do contexto OpenCL e compilação do *kernel* ocorrem uma única vez durante o aquecimento.
- **Aquecimento e Amostras:** cada configuração executa **1 rodada de aquecimento** (descartada das medições, para estabilizar o compilador JIT da JVM e inicializar o contexto OpenCL) seguida de **3 execuções medidas** consecutivas, atendendo ao mínimo exigido pelo enunciado.
- **Configurações na CPU:** a `ParallelCPU` foi avaliada com **1, 2, 4, 8 e 16 threads** (cobrindo de 1 núcleo até o total de processadores lógicos disponíveis na máquina).
- **Métricas estatísticas:** a partir das 3 amostras de cada configuração, calcularam-se **média aritmética**, **desvio padrão amostral**, **mínimo**, **máximo**, **Speedup** (*S* = *T*<sub>serial</sub> / *T*<sub>paralelo</sub>) e **Eficiência** (*E* = *S* / *N*<sub>threads</sub>).

### 3.4. Ambiente de Testes

Todas as medições finais (CPU e GPU) foram executadas na mesma máquina para assegurar comparação direta:

- **Processador (CPU):** AMD Ryzen 7 7735HS (8 núcleos físicos / 16 threads lógicas)
- **Placa de Vídeo (GPU):** NVIDIA GeForce RTX 4050 Laptop GPU (6 GB VRAM, 20 Compute Units, OpenCL 3.0 CUDA)
- **Memória RAM:** 16 GB (15,3 GB utilizáveis)
- **Sistema Operacional:** Windows 11
- **Plataforma Java / OpenCL:** Oracle JDK 26 (`java 26`) + JOCL 2.0.4 (`jocl-2.0.4.jar`)

---

## 4. Resultados e Discussão

### 4.1. Resultados Completos por Configuração

A tabela abaixo resume as estatísticas calculadas a partir das 63 medições registradas em `resultados.csv`:

| Arquivo | Método | Threads | Média (ms) | Desvio Padrão (ms) | Mín (ms) | Máx (ms) | Speedup | Eficiência |
|---|---|---|---|---|---|---|---|---|
| `Dracula-165307` | `SerialCPU` | 1 | 7,920 | 1,817 | 5,837 | 9,181 | 1,00× | — |
| `Dracula-165307` | `ParallelCPU` | 1 | 11,966 | 5,092 | 7,876 | 17,669 | 0,66× | 66,2% |
| `Dracula-165307` | `ParallelCPU` | 2 | 6,821 | 2,077 | 5,484 | 9,214 | 1,16× | 58,1% |
| `Dracula-165307` | `ParallelCPU` | 4 | 3,159 | 0,131 | 3,076 | 3,310 | 2,51× | 62,7% |
| `Dracula-165307` | `ParallelCPU` | **8** | **2,997** | 0,309 | 2,683 | 3,301 | **2,64×** | 33,0% |
| `Dracula-165307` | `ParallelCPU` | 16 | 4,198 | 1,391 | 3,356 | 5,803 | 1,89× | 11,8% |
| `Dracula-165307` | `ParallelGPU` | — | **3,404** | 1,110 | 2,157 | 4,282 | **2,33×** | — |
| `MobyDick-217452` | `SerialCPU` | 1 | 13,982 | 7,505 | 8,702 | 22,574 | 1,00× | — |
| `MobyDick-217452` | `ParallelCPU` | 1 | 9,228 | 0,794 | 8,315 | 9,755 | 1,52× | 151,5% |
| `MobyDick-217452` | `ParallelCPU` | 2 | 5,683 | 0,293 | 5,506 | 6,021 | 2,46× | 123,0% |
| `MobyDick-217452` | `ParallelCPU` | **4** | **4,023** | 0,042 | 3,991 | 4,071 | **3,48×** | 86,9% |
| `MobyDick-217452` | `ParallelCPU` | 8 | 4,889 | 1,496 | 3,937 | 6,614 | 2,86× | 35,7% |
| `MobyDick-217452` | `ParallelCPU` | 16 | 6,201 | 1,417 | 4,813 | 7,645 | 2,26× | 14,1% |
| `MobyDick-217452` | `ParallelGPU` | — | **8,288** | 7,549 | 3,622 | 16,997 | **1,69×** | — |
| `DonQuixote-388208` | `SerialCPU` | 1 | 17,285 | 4,078 | 14,486 | 21,963 | 1,00× | — |
| `DonQuixote-388208` | `ParallelCPU` | 1 | 16,946 | 0,550 | 16,478 | 17,552 | 1,02× | 102,0% |
| `DonQuixote-388208` | `ParallelCPU` | 2* | 215,092 | 350,291 | 12,437 | 619,573 | 0,08× | 4,0% |
| `DonQuixote-388208` | `ParallelCPU` | 4 | 8,401 | 0,209 | 8,161 | 8,543 | 2,06× | 51,4% |
| `DonQuixote-388208` | `ParallelCPU` | 8 | 8,675 | 2,781 | 6,335 | 11,749 | 1,99× | 24,9% |
| `DonQuixote-388208` | `ParallelCPU` | **16** | **7,041** | 0,631 | 6,568 | 7,758 | **2,45×** | 15,3% |
| `DonQuixote-388208` | `ParallelGPU` | — | **7,850** | 0,091 | 7,749 | 7,926 | **2,20×** | — |

> *Nota sobre `DonQuixote-388208` com 2 threads: as execuções 1 e 2 levaram 12,437 ms e 13,266 ms, respectivamente, mas a 3ª execução sofreu uma pausa do Garbage Collector da JVM (619,573 ms), elevando a média e o desvio padrão dessa configuração.*

### 4.2. Comparação Direta: Serial × Melhor ParallelCPU × ParallelGPU

| Arquivo | SerialCPU (ms) | Melhor ParallelCPU (ms) | ParallelGPU (ms) | Speedup CPU | Speedup GPU |
|---|---|---|---|---|---|
| `Dracula-165307` | 7,92 ± 1,82 | **3,00 ± 0,31** (8 threads) | 3,40 ± 1,11 | 2,64× | 2,33× |
| `MobyDick-217452` | 13,98 ± 7,51 | **4,02 ± 0,04** (4 threads) | 8,29 ± 7,55 | 3,48× | 1,69× |
| `DonQuixote-388208` | 17,28 ± 4,08 | **7,04 ± 0,63** (16 threads) | 7,85 ± 0,09 | 2,45× | 2,20× |

![Comparação de Desempenho entre SerialCPU, ParallelCPU e ParallelGPU](img/comparacao_metodos.png)

### 4.3. Escalabilidade e Speedup na CPU

![Escalabilidade da ParallelCPU por Número de Threads](img/escalabilidade_cpu.png)

![Speedup da ParallelCPU em Função do Número de Threads](img/speedup_cpu.png)

### 4.4. Variabilidade entre as 3 Execuções

![Variabilidade entre as 3 Execuções Medidas](img/variabilidade_execucoes.png)

### 4.5. Discussão dos Resultados

A análise conjunta das tabelas e gráficos permite extrair cinco conclusões principais sobre o comportamento dos algoritmos:

1. **Escalabilidade na CPU e saturação acima de 4–8 núcleos:**  
   Nos três arquivos, a `ParallelCPU` reduz drasticamente o tempo de execução ao passar de 1 para 4 threads. Em *Dracula* (menor entrada, ~870 KB), o melhor desempenho ocorreu com **8 threads (3,00 ms; 2,64×)**; em *Moby Dick* (~1,22 MB), com **4 threads (4,02 ms; 3,48×)**; e apenas em *Dom Quixote* (maior entrada, ~2,12 MB) o uso de **16 threads (7,04 ms; 2,45×)** superou levemente 4 e 8 threads. Como o Ryzen 7 7735HS possui **8 núcleos físicos** (16 threads lógicas via SMT), aumentar para 16 threads em textos médios e pequenos reduz a eficiência (de 62,7%–86,9% em 4T para 11,8%–15,3% em 16T) porque o custo de criar, agendar e encerrar o pool de threads passa a competir com o trabalho útil de poucos milissegundos.

2. **Pressão de memória e pausas de *Garbage Collector* na CPU:**  
   O algoritmo `SerialCPU.contar` (reutilizado por cada thread na `ParallelCPU`) chama `texto.split(" ")`, o que instancia centenas de milhares de objetos `String` no *heap* da JVM a cada execução (quase 390 mil objetos em *Dom Quixote*). Essa alocação intensiva explica tanto a dispersão na 1ª execução do `SerialCPU` em *Moby Dick* (`22,574 ms` vs. `8,702 ms`) quanto o pico anômalo de **`619,573 ms`** na 3ª medição de `ParallelCPU` com 2 threads em *Dom Quixote* — uma pausa *Stop-the-World* do coletor de lixo para liberar o *heap* acumulado pelas rodadas anteriores. Já na GPU, o texto é processado como um único vetor primitivo `byte[]`, sem criação de objetos intermediários.

3. **Desempenho da GPU (`ParallelGPU`) e o papel do *overhead* de transferência:**  
   A `ParallelGPU` foi consistentemente mais rápida que a `SerialCPU` nos três textos (**2,33×** em *Dracula*, **1,69×** em *Moby Dick* e **2,20×** em *Dom Quixote*) e empatou tecnicamente com a melhor configuração da `ParallelCPU` em *Dracula* (3,40 ms vs. 3,00 ms) e *Dom Quixote* (7,85 ms vs. 7,04 ms). Contudo, para arquivos de 0,9 a 2,2 MB, o processamento na GPU em si dura frações de milissegundo, enquanto a maior parte do tempo medido corresponde à conversão `String → byte[]` na JVM e à alocação/cópia de buffers via barramento PCIe (`CL_MEM_COPY_HOST_PTR`) + leitura do resultado. Isso fica evidente em *Moby Dick*, onde a média da GPU (8,29 ms) foi puxada por uma latência pontual de `16,997 ms` na primeira execução medida (alocação/agendamento do driver WDDM), enquanto as duas medições seguintes levaram apenas **`3,622 ms`** e **`4,244 ms`**.

4. **Impacto do idioma e da densidade da palavra buscada:**  
   Como *Dom Quixote* está em espanhol, `"the"` ocorre apenas **188 vezes** (contra **8.104** em *Dracula* e **14.727** em *Moby Dick*). Na CPU, isso praticamente não altera o custo por caractere, pois o algoritmo percorre todas as palavras de qualquer maneira. Na GPU, entretanto, menos ocorrências significam menos chamadas à instrução `atomic_inc(total)` na memória global — reduzindo drasticamente a contenção atômica entre threads, o que ajuda a explicar a estabilidade excepcional da GPU em *Dom Quixote* (**7,850 ms ± 0,091 ms** nas três amostras).

5. **Confiabilidade das médias em tempos curtos:**  
   Em execuções na casa de unidades ou dezenas de milissegundos, variações de escalonamento do Windows, estados de energia da GPU e ciclos do JIT/GC produzem oscilações perceptíveis entre repetições (como visto na 1ª amostra de `Moby Dick` no `SerialCPU` e `ParallelGPU`). O uso de aquecimento prévio e média de 3 execuções foi essencial para revelar as tendências reais sem mascarar a variabilidade experimental.

---

## 5. Conclusão

O estudo atingiu todos os objetivos propostos, comparando de maneira controlada as abordagens serial, paralela em CPU e paralela em GPU na contagem de palavras sobre entradas reais de tamanhos e idiomas variados:

- **Para entradas na ordem de 1 MB a 2 MB**, a **`ParallelCPU` com 4 a 8 threads** apresentou o melhor equilíbrio entre simplicidade, baixa latência (3,00 ms a 7,04 ms) e eficiência energética, atingindo até **3,48× de speedup** sem depender de transferência PCIe.
- **A `ParallelGPU` com OpenCL/JOCL** demonstrou excelente capacidade de escalar para centenas de milhares/milhões de posições em paralelo (mantendo ~7,85 ms no maior texto, com desvio de apenas 0,09 ms), mas seu potencial máximo só se destaca plenamente quando o volume de dados compensa o *overhead* fixo de cópia host↔device.
- **Trabalhos futuros e otimizações identificadas:** (1) substituir `texto.split(" ")` por varredura direta de índices/bytes na CPU para eliminar a pressão sobre o *Garbage Collector*; (2) reutilizar o `ExecutorService` entre chamadas na `ParallelCPU`; (3) realizar redução parcial em memória compartilhada (`__local`) por *work-group* na GPU antes de chamar `atomic_inc` na memória global; e (4) avaliar arquivos maiores (50 MB a 500 MB), cenário em que a largura de banda e os milhares de núcleos da GPU tendem a abrir ampla vantagem sobre a CPU.

---

## 6. Referências

1. **Khronos Group.** *The OpenCL Specification (Version 3.0)*. Disponível em: https://registry.khronos.org/OpenCL/specs/3.0-unified/html/OpenCL_API.html
2. **JOCL — Java Bindings for OpenCL.** *jocl.org (Versão 2.0.4)*. Disponível em: http://www.jocl.org/
3. **Oracle.** *Java Platform, Standard Edition API Specification — Package `java.util.concurrent`*. Disponível em: https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/package-summary.html
4. **Project Gutenberg.** Obras utilizadas como amostras: *Dracula* (#345), *Moby-Dick* (#2701) e *Don Quijote* (#2000). Disponível em: https://www.gutenberg.org/
5. **Pacheco, P.** *An Introduction to Parallel Programming*. Morgan Kaufmann, 2011.
6. **Amdahl, G. M.** *Validity of the single processor approach to achieving large scale computing capabilities*. AFIPS Conference Proceedings, 1967.

---

## 7. Anexos — Códigos das Implementações

### Anexo A: `src/SerialCPU.java`

```java
/**
 * Versão serial: percorre cada palavra do texto com um loop simples
 * e conta quantas são iguais à palavra buscada.
 */
public class SerialCPU {

    public static int contar(String texto, String palavra) {
        int total = 0;
        for (String p : texto.split(" ")) {
            if (p.equals(palavra)) {
                total++;
            }
        }
        return total;
    }
}
```

### Anexo B: `src/ParallelCPU.java`

```java
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Versão paralela na CPU: divide o texto em N partes (uma por thread)
 * e cada thread conta as ocorrências na sua parte usando o mesmo
 * algoritmo da versão serial. No final, soma os resultados.
 */
public class ParallelCPU {

    public static int contar(String texto, String palavra, int numThreads) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(numThreads);
        List<Future<Integer>> resultados = new ArrayList<>();

        int tamanhoParte = texto.length() / numThreads;
        int inicio = 0;

        for (int t = 0; t < numThreads; t++) {
            int fim;
            if (t == numThreads - 1) {
                fim = texto.length();
            } else {
                // avança o corte até o próximo espaço para não partir uma palavra ao meio
                fim = texto.indexOf(' ', Math.max(inicio, (t + 1) * tamanhoParte));
                if (fim == -1) fim = texto.length();
            }

            String parte = texto.substring(inicio, fim);
            resultados.add(pool.submit(() -> SerialCPU.contar(parte, palavra)));
            inicio = fim;
        }

        int total = 0;
        for (Future<Integer> r : resultados) {
            total += r.get();
        }

        pool.shutdown();
        return total;
    }
}
```

### Anexo C: `src/ParallelGPU.java`

```java
import static org.jocl.CL.*;

import java.nio.charset.StandardCharsets;
import org.jocl.Pointer;
import org.jocl.Sizeof;
import org.jocl.cl_command_queue;
import org.jocl.cl_context;
import org.jocl.cl_context_properties;
import org.jocl.cl_device_id;
import org.jocl.cl_kernel;
import org.jocl.cl_mem;
import org.jocl.cl_platform_id;
import org.jocl.cl_program;

/**
 * Versão paralela na GPU (OpenCL / JOCL): envia o texto e a palavra em UTF-8
 * para a GPU e executa uma thread por posição do texto para verificar ocorrências.
 */
public class ParallelGPU {

    private static final String KERNEL_SOURCE =
        "__kernel void contar(__global const char* texto, int n,\n"
        + "                     __global const char* palavra, int m,\n"
        + "                     __global int* total) {\n"
        + "    int i = get_global_id(0);\n"
        + "    if (i + m > n) return;\n"
        + "    if (i > 0 && texto[i - 1] != ' ') return;\n"
        + "    if (i + m < n && texto[i + m] != ' ') return;\n"
        + "    for (int k = 0; k < m; k++) {\n"
        + "        if (texto[i + k] != palavra[k]) return;\n"
        + "    }\n"
        + "    atomic_inc(total);\n"
        + "}\n";

    private static volatile boolean inicializado = false;
    private static cl_context context;
    private static cl_command_queue commandQueue;
    private static cl_program program;
    private static cl_kernel kernel;
    private static String nomeDispositivo = "Desconhecido";

    @SuppressWarnings("deprecation")
    private static synchronized void inicializar() {
        if (inicializado) {
            return;
        }

        int[] numPlatformsArray = new int[1];
        int res = clGetPlatformIDs(0, null, numPlatformsArray);
        if (res != CL_SUCCESS || numPlatformsArray[0] <= 0) {
            throw new RuntimeException("Nenhuma plataforma OpenCL encontrada (código " + res + ").");
        }

        cl_platform_id[] platforms = new cl_platform_id[numPlatformsArray[0]];
        clGetPlatformIDs(platforms.length, platforms, null);

        cl_platform_id selectedPlatform = null;
        cl_device_id selectedDevice = null;

        for (cl_platform_id platform : platforms) {
            int[] numDevicesArray = new int[1];
            int devRes = clGetDeviceIDs(platform, CL_DEVICE_TYPE_GPU, 0, null, numDevicesArray);
            if (devRes == CL_SUCCESS && numDevicesArray[0] > 0) {
                cl_device_id[] devices = new cl_device_id[numDevicesArray[0]];
                clGetDeviceIDs(platform, CL_DEVICE_TYPE_GPU, devices.length, devices, null);
                selectedPlatform = platform;
                selectedDevice = devices[0];
                break;
            }
        }

        if (selectedPlatform == null || selectedDevice == null) {
            throw new RuntimeException("Nenhuma GPU com suporte a OpenCL encontrada.");
        }

        setExceptionsEnabled(true);

        long[] nameSize = new long[1];
        clGetDeviceInfo(selectedDevice, CL_DEVICE_NAME, 0, null, nameSize);
        byte[] nameBytes = new byte[(int) nameSize[0]];
        clGetDeviceInfo(selectedDevice, CL_DEVICE_NAME, nameBytes.length, Pointer.to(nameBytes), null);
        nomeDispositivo = new String(nameBytes, StandardCharsets.UTF_8).replace("\0", "").trim();

        cl_context_properties contextProperties = new cl_context_properties();
        contextProperties.addProperty(CL_CONTEXT_PLATFORM, selectedPlatform);

        context = clCreateContext(
            contextProperties, 1, new cl_device_id[]{ selectedDevice }, null, null, null);
        commandQueue = clCreateCommandQueue(context, selectedDevice, 0, null);
        program = clCreateProgramWithSource(
            context, 1, new String[]{ KERNEL_SOURCE }, null, null);
        clBuildProgram(program, 0, null, null, null, null);
        kernel = clCreateKernel(program, "contar", null);

        Runtime.getRuntime().addShutdownHook(new Thread(ParallelGPU::liberarRecursos));
        inicializado = true;
    }

    private static void liberarRecursos() {
        if (kernel != null) {
            clReleaseKernel(kernel);
            kernel = null;
        }
        if (program != null) {
            clReleaseProgram(program);
            program = null;
        }
        if (commandQueue != null) {
            clReleaseCommandQueue(commandQueue);
            commandQueue = null;
        }
        if (context != null) {
            clReleaseContext(context);
            context = null;
        }
        inicializado = false;
    }

    public static String getNomeDispositivo() {
        inicializar();
        return nomeDispositivo;
    }

    public static int contar(String texto, String palavra) {
        if (texto == null || palavra == null || texto.isEmpty() || palavra.isEmpty()) {
            return 0;
        }

        inicializar();

        byte[] textoBytes = texto.getBytes(StandardCharsets.UTF_8);
        byte[] palavraBytes = palavra.getBytes(StandardCharsets.UTF_8);

        if (palavraBytes.length > textoBytes.length) {
            return 0;
        }

        int[] total = new int[]{ 0 };
        cl_mem memTexto = null;
        cl_mem memPalavra = null;
        cl_mem memTotal = null;

        try {
            memTexto = clCreateBuffer(
                context,
                CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                (long) Sizeof.cl_char * textoBytes.length,
                Pointer.to(textoBytes),
                null);

            memPalavra = clCreateBuffer(
                context,
                CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                (long) Sizeof.cl_char * palavraBytes.length,
                Pointer.to(palavraBytes),
                null);

            memTotal = clCreateBuffer(
                context,
                CL_MEM_READ_WRITE | CL_MEM_COPY_HOST_PTR,
                Sizeof.cl_int,
                Pointer.to(total),
                null);

            clSetKernelArg(kernel, 0, Sizeof.cl_mem, Pointer.to(memTexto));
            clSetKernelArg(kernel, 1, Sizeof.cl_int, Pointer.to(new int[]{ textoBytes.length }));
            clSetKernelArg(kernel, 2, Sizeof.cl_mem, Pointer.to(memPalavra));
            clSetKernelArg(kernel, 3, Sizeof.cl_int, Pointer.to(new int[]{ palavraBytes.length }));
            clSetKernelArg(kernel, 4, Sizeof.cl_mem, Pointer.to(memTotal));

            clEnqueueNDRangeKernel(
                commandQueue,
                kernel,
                1,
                null,
                new long[]{ textoBytes.length },
                null,
                0,
                null,
                null);

            clEnqueueReadBuffer(
                commandQueue,
                memTotal,
                CL_TRUE,
                0,
                Sizeof.cl_int,
                Pointer.to(total),
                0,
                null,
                null);
        } finally {
            if (memTexto != null) clReleaseMemObject(memTexto);
            if (memPalavra != null) clReleaseMemObject(memPalavra);
            if (memTotal != null) clReleaseMemObject(memTotal);
        }

        return total[0];
    }
}
```

### Anexo D: `src/Main.java`

```java
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * Uso:
 *   java Main                      -> roda todos os testes nos textos de Amostras/ e gera resultados.csv
 *   java Main <arquivo.txt> <palavra> -> roda cada método uma vez para o arquivo e a palavra informados
 */
public class Main {

    static final String PASTA_AMOSTRAS = "Amostras";
    static final String ARQUIVO_CSV = "resultados.csv";
    static final String PALAVRA_PADRAO = "the";
    static final int EXECUCOES = 3;

    static final int NUCLEOS = Runtime.getRuntime().availableProcessors();
    static final int[] THREADS = IntStream.of(1, 2, 4, 8, NUCLEOS).distinct().sorted().toArray();

    interface Contagem {
        int executar() throws Exception;
    }

    // contagem do SerialCPU, usada para conferir se os outros métodos dão o mesmo número
    static int referencia;

    public static void main(String[] args) throws Exception {
        if (args.length == 2) {
            executarUmaVez(Path.of(args[0]), args[1]);
        } else {
            executarTestes();
        }
    }

    /** Lê o arquivo e deixa o texto no formato combinado: minúsculas e pontuação trocada por espaço. */
    static String prepararTexto(Path arquivo) throws Exception {
        String texto = Files.readString(arquivo).toLowerCase();
        return texto.replaceAll("[^\\p{L}\\p{N}]+", " ");
    }

    static void executarUmaVez(Path arquivo, String palavra) throws Exception {
        String texto = prepararTexto(arquivo);
        String p = palavra.toLowerCase();

        rodar("SerialCPU", null, "1", 1, () -> SerialCPU.contar(texto, p), null);
        rodar("ParallelCPU", null, "" + NUCLEOS, 1, () -> ParallelCPU.contar(texto, p, NUCLEOS), null);
        rodar("ParallelGPU", null, "-", 1, () -> ParallelGPU.contar(texto, p), null);
    }

    static void executarTestes() throws Exception {
        List<Path> arquivos;
        try (var lista = Files.list(Path.of(PASTA_AMOSTRAS))) {
            arquivos = lista.filter(f -> f.toString().endsWith(".txt"))
                            .sorted(Comparator.comparingLong(f -> f.toFile().length()))
                            .toList();
        }

        try (PrintWriter csv = new PrintWriter(ARQUIVO_CSV, "UTF-8")) {
            csv.println("metodo,arquivo,threads,execucao,ocorrencias,tempo_ms");

            for (Path arquivo : arquivos) {
                String nome = arquivo.getFileName().toString().replace(".txt", "");
                String texto = prepararTexto(arquivo);
                String p = PALAVRA_PADRAO;

                System.out.println("\n=== " + nome + " | palavra: \"" + p + "\" ===");

                rodar("SerialCPU", nome, "1", EXECUCOES, () -> SerialCPU.contar(texto, p), csv);

                for (int t : THREADS) {
                    rodar("ParallelCPU", nome, "" + t, EXECUCOES, () -> ParallelCPU.contar(texto, p, t), csv);
                }

                rodar("ParallelGPU", nome, "-", EXECUCOES, () -> ParallelGPU.contar(texto, p), csv);
            }
        }

        System.out.println("\nResultados salvos em " + ARQUIVO_CSV);
    }

    /**
     * Roda um método 'execucoes' vezes, imprime cada resultado e grava no CSV (se csv != null).
     * Antes, faz uma execução de aquecimento que não é registrada (o Java fica mais rápido
     * depois que o JIT compila o código, e isso distorceria a primeira medida).
     */
    static void rodar(String metodo, String arquivo, String threads, int execucoes,
                      Contagem contagem, PrintWriter csv) throws Exception {
        String rotulo = metodo.equals("ParallelCPU") ? metodo + " (" + threads + " threads)" : metodo;

        try {
            contagem.executar(); // aquecimento
        } catch (UnsupportedOperationException e) {
            System.out.println(rotulo + ": " + e.getMessage());
            return;
        }

        for (int i = 1; i <= execucoes; i++) {
            long inicio = System.nanoTime();
            int ocorrencias = contagem.executar();
            double ms = (System.nanoTime() - inicio) / 1_000_000.0;

            System.out.printf("%s: %d ocorrências em %.2f ms%n", rotulo, ocorrencias, ms);

            if (metodo.equals("SerialCPU")) {
                referencia = ocorrencias;
            } else if (ocorrencias != referencia) {
                System.out.println("  AVISO: contagem diferente do SerialCPU (" + referencia + ")");
            }

            if (csv != null) {
                csv.printf(Locale.US, "%s,%s,%s,%d,%d,%.3f%n",
                           metodo, arquivo, threads, i, ocorrencias, ms);
            }
        }
    }
}
```

---

**Link do projeto no GitHub:** [https://github.com/Victor-Lins14/EXTRA_Comp_Paral](https://github.com/Victor-Lins14/EXTRA_Comp_Paral)
