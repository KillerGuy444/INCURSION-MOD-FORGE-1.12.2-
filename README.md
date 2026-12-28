# Incursion Mod — Minecraft 1.12.2 (Forge 14.23.5.2860, Java 8)

## Compilar
**Pelo GitHub (mais fácil):** envie esta pasta para um repositório. Na aba *Actions*, o fluxo
"Compilar mod" gera o `.jar` em *Artifacts*.

**No computador:** instale JDK 8 e Gradle 4.9 e rode `gradle build` nesta pasta
(a primeira vez baixa o Minecraft e demora). O jar sai em `build/libs/`.
Para testar sem instalar: `gradle runClient`.

## Instalar
Coloque o jar em `mods/` no **servidor e em todos os clientes**.

## Comandos (operador nível 2; em mundo solo, ative cheats)
| Comando | Efeito |
|---|---|
| `/Incursion L0004 L0021 5m` | Inicia (30s, 5m, 2h, 1h30m) |
| `/Incursion` ou `/Incursion 90s` | Usa as realidades padrão do arquivo |
| `/Incursion status` / `cancel` / `force` | Consulta, cancela, vai direto à colisão |
| `/Incursion reload` | Relê a configuração |

## Configuração: `config/incursion.json` (criado na 1ª execução, no servidor)
| Campo | Significado |
|---|---|
| `defaultRealityA`, `defaultRealityB`, `defaultDuration` | Usados quando o comando não informa |
| `cinematicSeconds` | Duração da cena (8 a 60) |
| `wipeEnderChest` | Apaga também o baú de Ender |
| `oldRealityIsDestroyed` | Quem volta ao mundo antigo (portal) é devolvido à nova realidade. Criativo/espectador são ignorados |
| `transferLateJoiners` | Quem estava offline ou morto é transferido (e perde o inventário) ao entrar/renascer |
| `dimensionTypeId`, `firstDimensionId` | Mude só se houver conflito com outro mod (reinicie) |
| `realities` | Por código: `texture`, `atmosphereColor`, `sizeMultiplier` (ideal 0.7 a 1.3), `rotationSpeed` |
| `visual.hud*` | Título (`%s` = códigos), cores, escala, altura |
| `visual.sky*` | Posição (azimute 180 = norte), separação e tamanho em graus, cor do céu |
| `visual.screenTintStrength`, `cameraShake`, `soundPitch` | 0 desliga tinta/tremor |
| `visual.explosionColor`, `explosionParticles` | Explosão (até 5000 partículas) |

As configurações visuais do servidor valem para todos os jogadores.
Textura própria: coloque um PNG 512×256 (mapa plano do planeta) em um resource pack, em
`assets/meupack/textures/planeta.png`, e use `"texture": "meupack:textures/planeta.png"`.

## Limitações
- Reiniciar o servidor durante a contagem cancela a incursão.
- O mundo antigo continua salvo no disco; faça backup antes, pois os inventários são apagados.
- Itens guardados por outros mods (ex.: Baubles, mochilas vinculadas ao jogador) não são apagados.
- As novas realidades compartilham relógio e clima com o mundo principal (padrão do Forge).
- Shaders (OptiFine) podem alterar a aparência dos planetas.

## Roteiro de teste
1. `/Incursion L0004 L0021 30s`: conferir título, contagem, planetas ao norte e tremores.
2. No zero: colisão, explosão e chegada com inventário, XP e efeitos zerados, sem tela de morte.
3. Morrer na nova realidade: deve renascer nela.
4. Repetir a incursão: deve criar outro mundo.
5. Com dois jogadores: sincronização; e entrar no servidor depois da incursão.
