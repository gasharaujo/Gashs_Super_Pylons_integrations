# Gash's Super Pylons Integrations

Addon de **Gasharaujo** para usar máquinas do Create e do Botania e conexões do Iron Pedestals com os Super Pylons. Use o JAR da versão exata do Minecraft e o loader indicado. [Releases](https://github.com/gasharaujo/Gashs_Super_Pylons_integrations/releases)

| Minecraft | Loader mínimo | Java | Create usado na validação |
| --- | --- | --- | --- |
| 1.20.1 | Forge 47.4.10 | 17 | Create 6.0.8 |
| 1.21.1 | NeoForge 21.1.248 | 21 | Create 6.0.10 |
| 26.1.2 | NeoForge 26.1.2.109 | 25 | Create: Adapted 1.27 |

O addon pode carregar sozinho. Para usar uma integração, instale também o Super Pylons 1.2.0 ou mais recente e a versão do outro mod para seu Minecraft e loader. [Super Pylons](https://github.com/gasharaujo/gash_super_pylons/releases) · [Create](https://www.curseforge.com/minecraft/mc-mods/create/files/all) · [Create: Adapted para 26.1.2](https://www.curseforge.com/minecraft/mc-mods/create-adapted/files/9031199)

## Create

1. Clique com o botão direito no Super Pylon segurando a máquina. Ela ocupa o slot de **Processing**.
2. Coloque um inventário ou tanque no lado de trabalho do pylon para receber o resultado. O lado inicial é para baixo.
3. Para vincular auxiliares, agache e clique no pylon da máquina com a chave do Super Pylons em modo de vínculo. Clique normalmente nos auxiliares com a chave. Repita no mesmo auxiliar para desvincular. Os auxiliares vinculados exibem cogwheels orbitando o núcleo.
4. Forneça combustível em um inventário horizontal adjacente ou energia no pylon ou em outro pylon adjacente. Cada operação custa 200 ticks de combustível ou 1.000 FE, como no Processing original. Speed aumenta a frequência e Quantity aumenta as operações por ciclo.

O alcance dos auxiliares começa em dois blocos e aumenta em um bloco por nível de Range. Use Shift e botão direito com a mão vazia para remover os upgrades na ordem normal do pylon e depois a máquina. Esvazie a saída pendente e drene o Spout antes de removê-lo.

Instale o upgrade de Filtro em um pylon com máquina do Create para configurar a aba **Saída**. Ela tem sua própria lista de itens ou tags e pode aceitar ou bloquear os resultados. A aba **Entrada** mantém as regras de entrada do pylon. Se o resultado for bloqueado, a operação preserva os ingredientes e o combustível.

| Máquina | Auxiliares | Entradas |
| --- | --- | --- |
| Spout | 1 | Líquido no principal, item da esteira ou depot no auxiliar |
| Encased Fan | 1 | Item no principal, fogueira, fluido ou outro catalisador do fan no auxiliar |
| Deployer | 1 | Item segurado pelo Deployer no principal, item da esteira ou depot no auxiliar |
| Mechanical Press sobre depot | 0 | Item no principal |
| Crushing Wheel, Millstone, Mechanical Saw e lixa | 0 | Item no principal. A lixa exige Super Upgrade e gasta durabilidade. |
| Mechanical Mixer e prensagem com Basin | Sem limite fixo | Itens e fluidos no principal e nos auxiliares |

A prensa usa a prensagem comum primeiro quando está sem auxiliares. Ela tenta compactar se o item não tiver receita de prensagem, ou usa o modo Basin quando houver auxiliares vinculados. Receitas Heated e Superheated aceitam calor no bloco adjacente ou até dois blocos diretamente abaixo do pylon. Burners de addons são reconhecidos quando fornecem calor pelo Basin ou pela API de aquecedores do Create. Um auxiliar pode usar os upgrades normais de armazenamento e tanque.

## Botania e Botania Revived

Use o Botania no Forge 1.20.1 e o Botania Revived no NeoForge 1.21.1 ou 26.1.2. Instale a máquina no slot **Processing** com botão direito. Vincule os auxiliares com a chave, como no Create. Pétalas místicas orbitam o núcleo dos pylons auxiliares.

Na 26.1.2, o Botania Revived 2.0.4 foi validado no NeoForge 26.1.2.126. No NeoForge 26.1.2.109, essa versão do Botania Revived falha na inicialização mesmo quando o addon está ausente.

Pylons com armazenamento de líquidos recebem mana de flores e de bursts. Uma Mana Pool padrão cheia equivale a **10 baldes** de mana líquida. Cabos e conexões de líquidos usam essa escala. As receitas consomem o custo de mana do Botania, com 500 de mana por troca no Gateway.

| Máquina | Auxiliares | Entradas |
| --- | --- | --- |
| Mana Pool | Até 1 | Item e mana no principal. O auxiliar guarda o catalisador quando a receita exige. |
| Runic Altar | Sem limite fixo | Livingrock ou reagente no principal. Os auxiliares guardam os ingredientes. |
| Elven Gateway Core | Sem limite fixo | Mana no principal e itens de troca nos auxiliares. |
| Terrestrial Agglomeration Plate | Sem limite fixo | Mana no principal e ingredientes nos auxiliares. |
| Petal Apothecary | Sem limite fixo | Semente ou reagente no principal, ingredientes nos auxiliares e um balde de água no principal ou em um auxiliar. |

Quando há várias receitas elegíveis, o pylon aplica os filtros de **Entrada** e **Saída** antes de executar a primeira receita possível em ordem de ID. Os resultados vão para o inventário no lado de trabalho do pylon.

## Iron Pedestals

- **Pylon → pedestal**. Clique no pylon com o cabo de recurso do Super Pylons e clique no pedestal para concluir. Repita com um cabo do mesmo tipo para desfazer e recuperar o cabo instalado.
- **Pedestal → pylon**. Selecione o pedestal como emissor com o Linking Tool do Iron Pedestals e clique no pylon. O destino recebe os recursos que seu tipo de armazenamento aceita.

A integração foi implementada para os blocos e a ferramenta do Iron Pedestals (`ironpedestals`). O JAR Iron Pedestals 0.0.5 localizado exige Minecraft 26.3. As conexões ainda precisam de validação com uma versão do Iron Pedestals que rode em um dos três alvos deste addon.

## Configuração

O jogo cria `config/gash_super_pylons_integrations.properties` na primeira execução. Defina `create=false`, `botania=false` ou `iron_pedestals=false` para desligar a respectiva integração. As opções `create.<máquina>` e `botania.<máquina>` desligam máquinas individuais. Reinicie o jogo ou servidor após editar o arquivo.

## Compilação

Execute `./gradlew build` no diretório `forge-1.20.1`, `neoforge-1.21.1` ou `neoforge-26.1.2` com o Java correspondente. No Windows, use `gradlew.bat build`.

Cada JAR é gerado em `build/libs` no respectivo diretório. O build usa o JAR oficial do Super Pylons 1.2.0 para compilar. A opção `-PsuperPylonsJar=<arquivo>` permite apontar para uma cópia local.
