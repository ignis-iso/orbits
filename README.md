# Orbits

Mod para **Minecraft 26.3 e 26.4** com **Fabric** (um jar para cada versão) que solta a lua do sol. No vanilla a lua fica sempre do lado oposto do sol. Aqui ela segue a própria órbita, do jeito que se espera na vida real, mas sem sair do visual do jogo:

- **A posição acompanha a fase.** A lua nasce um pouco mais tarde a cada dia (45° por dia, já que o mês do Minecraft tem 8 dias). O lado iluminado da lua fica sempre voltado para o sol.
  - Na lua cheia, ela nasce no pôr do sol e fica no céu a noite toda.
  - No quarto crescente, ela nasce perto do meio-dia e aparece de tarde, **com o sol ainda no céu**.
  - No quarto minguante, ela nasce de madrugada e ainda está alta de manhã.
  - Na lua nova, ela fica junto do sol (e não aparece).

  O ciclo de fases continua o do vanilla: a fase desenhada é quase sempre a mesma que o jogo usa para spawn de slimes e afins (no máximo meia fase de diferença).
- **A lua não passa sempre pelo mesmo caminho do sol.** A órbita é inclinada. Ao longo do mês a lua passa ora ao norte, ora ao sul do caminho do sol, e o céu de cada noite fica um pouco diferente.
- **Eclipses.** Elas só acontecem quando a lua nova ou a lua cheia cai perto de um dos nodos, os pontos onde a órbita da lua cruza o caminho do sol. Os nodos andam, então as "temporadas de eclipse" voltam mais ou menos a cada 47 dias do jogo:
  - **Eclipse solar:** a lua cobre o sol de verdade. Quanto mais ela cobre, mais escurecem o céu, as nuvens e a luz do mundo. Na totalidade o céu fica em crepúsculo, aparecem estrelas, e o brilho em volta do sol vira uma coroa. O horizonte fica com um brilho fosco em volta, como num eclipse de verdade.
  - **Total ou anular:** a lua fica um pouco maior no perigeu e um pouco menor no apogeu. Quando ela está perto, o eclipse é **total**. Quando está longe, sobra um **anel** de sol em volta dela.
  - **Eclipse lunar:** a lua entra na sombra da Terra. Primeiro escurece de leve na penumbra, depois a umbra avança sobre ela, pixel a pixel, e a deixa cor de cobre ou vermelho-escuro.
- **Planetas.** Mercúrio, Vênus, Marte, Júpiter e Saturno aparecem como pontos de luz coloridos entre as estrelas, nas órbitas reais (com as posições de 1º de janeiro de 2000), e com o ano escalado como o mês: ele dura uns 99 dias do jogo.
  - Mercúrio e Vênus nunca se afastam muito do sol (até 28° e 47°): aparecem só como estrela da tarde, logo depois do pôr do sol, ou como estrela da manhã, antes do nascer.
  - Marte, Júpiter e Saturno andam devagar entre as estrelas e, perto da oposição, andam para trás por um tempo (o movimento retrógrado). Marte fica bem mais brilhante quando está perto da Terra.
  - Vênus, o mais brilhante, aparece logo no começo do crepúsculo; os mais fracos esperam o céu escurecer. A lua esconde os planetas quando passa na frente deles, e num eclipse solar total os que estão perto do sol aparecem.
  - **Com luneta ou mod de zoom**, o ponto vira disco: Vênus e Mercúrio mostram as fases (crescente, meia, gibosa) com o lado iluminado voltado para o sol; Marte, as calotas polares e as manchas escuras girando; Júpiter, as faixas e a Grande Mancha Vermelha girando, com as quatro luas galileanas mudando de lugar de uma noite para a outra; Saturno, os anéis, que abrem e fecham ao longo da órbita dele (de frente a de perfil), e Titã. O tamanho de cada disco segue o tamanho aparente real (Vênus cresce quando chega perto da Terra, Marte na oposição), ampliado 30 vezes. Com zoom, as estrelas continuam pontos, como num telescópio, e os planetas mais brilhantes aparecem também de dia.
  - Para os planetas andarem entre as estrelas como no céu real, as estrelas dão uma volta a menos que o sol por ano: as constelações de cada estação mudam aos poucos (no vanilla elas ficam presas ao sol).
- **Tudo é calculado a partir do relógio do mundo.** Não há estado salvo nem nada a sincronizar: todos os jogadores com o mod (e as mesmas configurações) veem o mesmo céu, e os eclipses de um mundo são previsíveis.

Com as configurações padrão, em média:

| | visível a cada |
|---|---|
| eclipse solar parcial | ~49 dias |
| eclipse solar total | ~220 dias (totalidade de até 20 s) |
| eclipse solar anular | ~670 dias |
| eclipse lunar parcial | ~53 dias |
| eclipse lunar total | ~91 dias |

Um eclipse solar total ou anular leva uns 4 a 5 minutos de tempo real do primeiro ao último contato, e um lunar total fica de 6 a 8 minutos na umbra (os parciais, menos). Num mundo novo, o primeiro eclipse solar total cai perto do dia 36.

## Comando

- `/orbits` mostra a fase, onde a lua está em relação ao sol, a distância dela ao caminho do sol e o tamanho em relação ao sol, além do eclipse em andamento, se houver.
- `/orbits planets` diz onde está cada planeta: perto demais do sol, estrela da tarde, estrela da manhã, visível boa parte da noite ou em oposição.
- `/orbits eclipses [quantidade]` lista os próximos eclipses: o dia e a hora do máximo, o tipo, quanto do sol ou da lua fica coberto, a duração, a duração da totalidade e se acontece com o sol (ou a lua) abaixo do horizonte.
- `/orbits reload` relê o arquivo de configuração.

O comando é do cliente, então funciona em qualquer servidor.

## Configuração

`config/orbits.json`:

| opção | padrão | o que faz |
|---|---|---|
| `celestialSize` | `0.6` | tamanho do sol e da lua em relação ao vanilla (`1.0` é o tamanho vanilla). Os eclipses acompanham o tamanho. |
| `orbitInclination` | `28.0` | quanto (em graus) a lua pode se afastar do caminho do sol. Menos que isso dá mais eclipses; `0` dá um eclipse a cada lua nova e a cada lua cheia. |
| `realisticMoonSize` | `true` | a lua do tamanho do sol (que varia com a distância), como na vida real. Com `false` ela volta ao tamanho vanilla, menor que o sol, e só há eclipses solares anulares. |
| `planets` | `true` | mostra os planetas. |
| `planetMagnification` | `30.0` | quantas vezes maior que na vida real cada planeta é desenhado de perto. Com 30, a luneta já mostra as fases, as faixas e os anéis; mods de zoom mostram mais. |
| `planetSizes` | `1.0` cada | o tamanho de cada planeta (`mercury`, `venus`, `mars`, `jupiter`, `saturn`) em relação a isso. Para um céu mais fantasioso, com planetas grandes e detalhados a olho nu, use valores como `10` a `40`: eles escondem as estrelas atrás e aparecem de dia como a lua. |
| `eclipseDarkening` | `true` | escurece o céu, as nuvens e a luz durante um eclipse solar. |

Jogadores no mesmo servidor só veem o mesmo céu se usarem as mesmas opções de órbita.

## Compatibilidade

- Só precisa estar no cliente: funciona em qualquer servidor, inclusive vanilla. O servidor continua com a lua vanilla (fase, spawn de mobs e níveis de luz não mudam). Só a imagem muda.
- A posição e a fase da lua entram pelos atributos de ambiente do jogo (`visual/moon_angle` e `visual/moon_phase`). Outros mods que leem esses atributos, como renderizadores de nuvens que iluminam as nuvens pela lua, veem a lua no lugar certo. Eles só não veem a latitude dela (o quanto ela sai do caminho do sol).
- Shader packs (Iris) desenham o próprio céu e calculam a lua por conta própria, então não mostram a órbita nem os eclipses.
- O zoom é lido da projeção com que o mundo é desenhado, então funciona com a luneta e com mods de zoom que estreitam o campo de visão (como Zoomify e Ok Zoomer).
- Resource packs que trocam as texturas do sol e da lua funcionam: o mod lê a forma do disco (redonda, quadrada ou outra) nas próprias texturas, e o eclipse recorta o sol pela silhueta real da lua. O tamanho do disco usado nas previsões de `/orbits eclipses` continua o do vanilla (o quarto central da textura).

## Compilar

Precisa do Java 25 ou mais novo.

```
./gradlew build -Pmc=26.4     # build/26.4/libs/orbits-1.0.0+26.4.jar
./gradlew build -Pmc=26.3     # build/26.3/libs/orbits-1.0.0+26.3.jar
./build-all.sh                # os dois, copiados para dist/
```

Testes:

```
./gradlew test                         # o modelo da órbita e a frequência dos eclipses
./gradlew runClientGameTest -Pmc=26.4  # abre o jogo e tira screenshots do céu e dos primeiros eclipses
```

Os screenshots ficam em `build/<versão>/run/clientGameTest/screenshots/` (ou em `run/clientGameTest/screenshots/`). Com `ORBITS_FOCUS=solar` (ou `lunar`, `day`, `planets` ou `zoom`), o teste tira só aquelas fotos; as de `zoom` simulam um mod de zoom (10 e 40 vezes) e planetas grandes.

As texturas dos planetas vistos de perto são geradas por `tools/planet_textures.py` (Python com Pillow); rode de novo depois de mudá-lo.
