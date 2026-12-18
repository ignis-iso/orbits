# Orbits

Mod para **Minecraft 26.3 e 26.4.1** com **Fabric** (um jar para cada versão) que solta a lua do sol. No vanilla a lua fica sempre do lado oposto do sol. Aqui ela segue a própria órbita, do jeito que se espera na vida real, mas sem sair do visual do jogo:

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
- **Noites claras e escuras.** A luz da noite segue a lua: com a lua cheia alta no céu a noite fica um pouco mais clara que no vanilla; com lua crescente ou minguante, mais escura; com lua nova, ou com a lua abaixo do horizonte, sobra só a luz das estrelas. Nuvens de chuva e eclipses lunares também tiram luz. Há ainda um modo de **escuridão total**: sem nenhuma luz grande no céu (lua nova, lua abaixo do horizonte, eclipse lunar total ou a totalidade de um eclipse solar), o que não tem luz própria fica um breu, e só tochas, lava e afins iluminam. Só a imagem muda: o nível de luz que o servidor usa (spawn de mobs, plantações) continua o do vanilla.
- **Outros sistemas solares.** O sistema solar inteiro é um arquivo JSON: os planetas, as órbitas, as luas de cada planeta, luas extras para o mundo e a duração do ano. Dá para trocar o sistema por outro, mudar o real ou criar um do zero, num resource pack ou na pasta de config (veja [Sistemas solares](#sistemas-solares)). O mod traz dois: `orbits:sol`, o real, e `orbits:menagerie`, um sistema fantasioso e compacto, com planetas enormes no céu, que também serve de modelo.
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
- `/orbits system` lista os sistemas solares disponíveis; `/orbits system <id>` troca o do céu (e grava na configuração).
- `/orbits reload` relê o arquivo de configuração e os sistemas da pasta `config/orbits/systems/`.

O comando é do cliente, então funciona em qualquer servidor.

## Configuração

Com o [Mod Menu](https://modrinth.com/mod/modmenu) instalado, o botão de configurar do Orbits abre uma tela com todas as opções abaixo (sliders e botões do próprio jogo). As mudanças aparecem no céu na hora e são gravadas ao sair da tela. O mod continua funcionando sem o Mod Menu: aí as opções ficam só no arquivo `config/orbits.json`:

| opção | padrão | o que faz |
|---|---|---|
| `celestialSize` | `0.6` | tamanho do sol e da lua em relação ao vanilla (`1.0` é o tamanho vanilla). Os eclipses acompanham o tamanho. |
| `sunSize` | `1.0` | o tamanho do sol em relação a isso, vezes o tamanho do sol do próprio sistema solar. Com a lua do tamanho do sol, ela acompanha, e os eclipses continuam iguais. |
| `orbitInclination` | `28.0` | quanto (em graus) a lua pode se afastar do caminho do sol. Menos que isso dá mais eclipses; `0` dá um eclipse a cada lua nova e a cada lua cheia. |
| `realisticMoonSize` | `true` | a lua do tamanho do sol (que varia com a distância), como na vida real. Com `false` ela volta ao tamanho vanilla, menor que o sol, e só há eclipses solares anulares. |
| `planets` | `true` | mostra os planetas. |
| `solarSystem` | `"orbits:sol"` | o sistema solar do céu. Troque por `"orbits:menagerie"` para um céu de planetas gigantes, ou pelo id de um sistema seu (veja abaixo). |
| `planetMagnification` | `30.0` | quantas vezes maior que na vida real cada planeta é desenhado de perto. Com 30, a luneta já mostra as fases, as faixas e os anéis; mods de zoom mostram mais. |
| `planetSizes` | `1.0` cada | o tamanho de cada planeta, pelo `id` dele no sistema solar (`mercury`, `venus`, `mars`, `jupiter`, `saturn` no real), em relação a isso. Planetas que não aparecem aqui ficam com `1`. Para um céu mais fantasioso, com planetas grandes e detalhados a olho nu, use valores como `10` a `40`: eles escondem as estrelas atrás e aparecem de dia como a lua. |
| `eclipseDarkening` | `true` | escurece o céu, as nuvens e a luz durante um eclipse solar. |
| `nightLight` | `"moon"` | a luz da noite. `"vanilla"`: toda noite igual. `"moon"`: segue a parte iluminada da lua e a altura dela no céu (lua cheia alta: 1,25× a noite vanilla; sem lua: 0,3×, a luz das estrelas), menos com chuva e em eclipse lunar. `"dark"`: só as luzes grandes do céu iluminam (sem lua no céu, com a lua na sombra da Terra ou na totalidade de um eclipse solar, breu); a luz ambiente some também, então cavernas sem tocha ficam totalmente escuras, de dia e de noite. |

Jogadores no mesmo servidor só veem o mesmo céu se usarem as mesmas opções de órbita.

## Sistemas solares

Um sistema solar é um JSON em `assets/<namespace>/orbits/systems/<nome>.json` num resource pack (id `<namespace>:<nome>`) ou em `config/orbits/systems/<nome>.json` (id `<nome>`). Para usar, ponha o id em `solarSystem` ou rode `/orbits system <id>`. Os resource packs são relidos com F3+T; a pasta de config, com `/orbits reload`.

O jeito mais fácil de começar é copiar um dos dois que vêm no mod e mudar o que quiser:

- [`sol.json`](src/main/resources/assets/orbits/orbits/systems/sol.json): o sistema solar real, com as luas de Júpiter e Titã.
- [`menagerie.json`](src/main/resources/assets/orbits/orbits/systems/menagerie.json): um sistema inventado, com um sol redondo, alaranjado e maior, e cinco planetas próximos e grandes no céu: Cinder (lava), Verdance (verde, com nuvens), Brine (oceano com tempestades), Carousel (gigante com anéis e três luas) e Rime (gelo). Tem também Pip, uma segunda lua do mundo. As texturas são geradas por [`tools/menagerie_textures.py`](tools/menagerie_textures.py), que também serve de modelo para gerar as suas.

Todos os campos têm padrão: o arquivo só precisa ter o que muda. Os períodos são em **dias do sistema**, as distâncias em **órbitas do mundo** (unidades astronômicas, no real) e os ângulos em graus.

**Sistema**

| campo | padrão | o que é |
|---|---|---|
| `name` | `""` | o nome mostrado em `/orbits system`. |
| `day` | `0.2709` | quantos dias do Minecraft dura um dia do sistema. No real, o ano tem tantos dias do jogo quanto meses sinódicos (de 8 dias): `8 / 29.53`. |
| `year` | `365.25636` | o ano do mundo, em dias do sistema: o sol dá uma volta entre as estrelas nesse tempo. |
| `sun` | o do vanilla | o sol do sistema (veja abaixo). |
| `home.orbit` | a da Terra | a órbita do mundo de onde se olha o céu. |
| `home.moons` | `[]` | luas do mundo **além** da lua do vanilla (que continua com as fases e os eclipses dela). |
| `planets` | `[]` | os planetas. |

**Sol** (`sun`): `texture` (a imagem, padrão `"minecraft:sun"`), `color` (tinge a imagem, padrão `"#FFFFFF"`) e `size` (multiplica o tamanho do sol, padrão `1`). A imagem segue o formato do `sun.png` do vanilla: o disco brilhante fica no quarto do meio da imagem (8 de 32 pixels), e é esse disco que a lua cobre nos eclipses, com o formato que ele tiver (o do Menagerie é redondo). De dia, a cor quase não aparece, porque o céu soma a cor do sol por cima e satura. Ela aparece no amanhecer e no entardecer.

**Órbita** (`orbit`): `axis` (semieixo maior), `eccentricity`, `inclination`, `node` (longitude do nodo ascendente), `longitude` (longitude média no tick 0), `perihelion` (longitude do periélio) e `period` (em dias; `0` calcula pela terceira lei de Kepler a partir do ano).

**Planeta**

| campo | padrão | o que é |
|---|---|---|
| `id` | obrigatório | o nome usado em `planetSizes` e nos arquivos de idioma (`orbits.planet.<id>`). |
| `name` | o `id` | o nome mostrado quando nenhum arquivo de idioma tem um. |
| `orbit` | obrigatório | a órbita em volta do sol. |
| `color` | `"#FFFFFF"` | a cor do ponto de luz (e do disco, se a aparência tiver `tint`). |
| `brightness` | `0.6` | de 0 a 1: quanto mais brilhante, mais cedo aparece no crepúsculo. |
| `point` | `0.3` | metade da largura do ponto de luz a 100 blocos (as estrelas têm de 0.15 a 0.25). |
| `brightensNear` | só os de fora | se o brilho aumenta quando o planeta chega perto. |
| `diameter` | `10` | o tamanho aparente, em segundos de arco, a uma órbita do mundo de distância (ampliado por `planetMagnification`). Com o padrão de 30 vezes, cada 100″ dá cerca de 0,7 bloco de raio a essa distância. |
| `size` | `1` | multiplica o tamanho no céu, antes do `planetSizes` do jogador. |
| `rotation` | `0` | dias para girar uma vez (negativo: ao contrário; `0`: não gira). |
| `look` | um disco branco com fases, tingido | a aparência de perto (veja abaixo). |
| `rings` | nenhum | `tilt` (inclinação dos anéis e do equador em relação à órbita) e `equinox` (onde na órbita o sol cruza os anéis). |
| `moons` | `[]` | as luas do planeta. |

**Lua de planeta** (`moons`): `name`, `radius` (raio da órbita, em raios do planeta), `period` (dias; negativo anda ao contrário), `start` (graus a partir do lado de trás do planeta no tick 0), `brightness` (de 0 a 1: quanto zoom precisa para aparecer), `color`, `size` (o raio da lua em raios do planeta; com `0` ela é sempre um ponto) e `look`.

**Lua do mundo** (`home.moons`): `id`, `name`, `period` (dias de uma lua nova até a próxima), `start` (graus a leste do sol no tick 0; 180 é cheia), `inclination`, `node`, `diameter` (em graus no céu; a lua do vanilla tem uns 5 no `celestialSize` padrão), `brightness`, `color` e `look`.

**Aparência** (`look`): uma imagem do atlas celestial (`assets/<namespace>/textures/environment/celestial/<caminho>.png`), ou uma série numerada delas (`<caminho>_00.png`, `_01`...). O céu escolhe a imagem `n = (anel × phases + fase) × turns + giro`.

| campo | padrão | o que é |
|---|---|---|
| `texture` | `"orbits:planet/phase"` | o `namespace:caminho` da imagem, ou o começo do nome da série. |
| `phases` | `1` | imagens da nova (toda escura) à cheia, iluminadas pela direita; o céu vira esse lado para o sol. O lado escuro deve ser preto: o céu soma a imagem por cima, então o preto fica transparente. |
| `turns` | `1` | imagens de uma volta em torno do eixo, com o equador da esquerda para a direita e o norte para cima. |
| `rings` | `1` | imagens dos anéis abrindo, de perfil até aberto, a cada `ringStep` graus (padrão `3`), com a face norte para nós. A face sul é a mesma imagem invertida. |
| `fill` | `1` | o raio do corpo em relação à metade da largura da imagem (menos que 1 deixa espaço para os anéis). |
| `tint` | `false` | tinge a imagem com a cor do corpo (uma imagem branca serve para vários). |

Uma imagem que falta aparece como a textura roxa e preta de "textura ausente", para quem está montando o pack ver o que falta.

## Compatibilidade

- Só precisa estar no cliente: funciona em qualquer servidor, inclusive vanilla. O servidor continua com a lua vanilla (fase, spawn de mobs e níveis de luz não mudam). Só a imagem muda.
- A posição e a fase da lua entram pelos atributos de ambiente do jogo (`visual/moon_angle` e `visual/moon_phase`). Outros mods que leem esses atributos, como renderizadores de nuvens que iluminam as nuvens pela lua, veem a lua no lugar certo. Eles só não veem a latitude dela (o quanto ela sai do caminho do sol).
- Shader packs (Iris) desenham o próprio céu e calculam a lua por conta própria, então não mostram a órbita nem os eclipses.
- O zoom é lido da projeção com que o mundo é desenhado, então funciona com a luneta e com mods de zoom que estreitam o campo de visão (como Zoomify e Ok Zoomer).
- Resource packs que trocam as texturas do sol e da lua funcionam: o mod lê a forma do disco (redonda, quadrada ou outra) nas próprias texturas, e o eclipse recorta o sol pela silhueta real da lua. O tamanho do disco usado nas previsões de `/orbits eclipses` continua o do vanilla (o quarto central da textura).

## Compilar

Precisa do Java 25 ou mais novo.

```
./gradlew build -Pmc=26.4.1   # build/26.4.1/libs/orbits-1.1.1+26.4.1.jar
./gradlew build -Pmc=26.3     # build/26.3/libs/orbits-1.1.1+26.3.jar
./build-all.sh                # os dois, copiados para dist/
```

Testes:

```
./gradlew test                         # o modelo da órbita e a frequência dos eclipses
./gradlew runClientGameTest -Pmc=26.4.1  # abre o jogo e tira screenshots do céu e dos primeiros eclipses
```

Os screenshots ficam em `build/<versão>/run/clientGameTest/screenshots/` (ou em `run/clientGameTest/screenshots/`). Com `ORBITS_FOCUS=solar` (ou `lunar`, `day`, `planets`, `zoom`, `menagerie`, `config` ou `night`), o teste tira só aquelas fotos; as de `zoom` simulam um mod de zoom (10 e 40 vezes) e planetas grandes.

O ícone do mod é gerado por `tools/icon.py`. As texturas dos planetas vistos de perto são geradas por `tools/planet_textures.py` (Python com Pillow) e as do Menagerie por `tools/menagerie_textures.py` (Python com numpy e Pillow); rode de novo depois de mudá-los.
