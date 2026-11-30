<div align="center">

<img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/icon.png" width="128" alt="TACZ: Assembler icon">

# TACZ: Assembler

![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-62B47A?style=flat-square)
![Forge](https://img.shields.io/badge/Forge-47.x-E04E14?style=flat-square)
![TACZ 1.1.8 to 1.2](https://img.shields.io/badge/TACZ-1.1.8%20to%201.2-3A74C4?style=flat-square)

![The Ammunition Press](https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/hero.png)

</div>

**TACZ: Assembler adds the Ammunition Press, a powered workshop machine that keeps you stocked with ammo for [Timeless and Classics Zero](https://modrinth.com/mod/timeless-and-classics-zero).** Imprint a blueprint once, feed it copper, gunpowder and energy, and it presses batch after batch of rounds while you're out using them.

The press reads TACZ's own Gun Smith Table recipes, so every ammo type works, including the ones your gun packs add.

**Requires [TACZ](https://modrinth.com/mod/timeless-and-classics-zero) and [GeckoLib](https://modrinth.com/mod/geckolib).** [JEI](https://modrinth.com/mod/jei) and [Jade](https://modrinth.com/mod/jade) are supported.

***

## Primary Features

### Press Any TACZ Ammo

![The press stamping a batch](https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/stamping.gif)

The press makes anything the Gun Smith Table can, from the same ingredients. Put a Blank Ammo Blueprint and one round of the ammo you want into the press, hit Imprint, and it remembers that ammo for good. Bigger rounds cost more: a batch of 9mm takes 1,000 FE and two seconds, while a batch of .50 BMG takes 7,550 FE and almost nine.

### Imprint a Blueprint Once

<img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/imprint.png" width="49%" alt="A blank blueprint and a 9mm round, ready to imprint"> <img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/console.png" width="49%" alt="The imprinted 9mm blueprint in the press">

The press learns what to make from an Ammo Blueprint. Craft a Blank Ammo Blueprint, put it in the press's blueprint slot, and drop one round of the ammo you want into any input slot. An **Imprint** button appears: press it and the round is used up, and the blueprint now reads "9mm Bullet, makes 50 per batch". From then on the input row shows exactly which ingredients that ammo needs.

The blueprint stays in the press and works for every batch after that. Craft an imprinted blueprint with a blank one to copy it for your next press, or craft it on its own to wipe it clean.

### Built for Automation

Set each face to input, output, both or off, and coloured markers on the block show the setup at a glance. Pipes and hoppers can only insert the ingredients the blueprint calls for, so a stray stack of cobblestone never clogs the input row. Turn on auto-output and finished ammo moves straight into the chest next to it.

### Stocked, Not Overflowing

Give the press a stock limit and it stops starting new batches once that much ammo sits in its output and the chests around it. Spend a few magazines and it picks back up on its own. Comparators can read how full the output is, and redstone control can switch the press on and off.

### Fills Your Ammo Boxes

![The console with the box column](https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/console.png)

Drop an empty TACZ ammo box (iron, gold or diamond) into the box column, and finished rounds go straight into it instead of piling up as loose stacks. The arrow fills as the box does, and full boxes move to the slot below, ready to grab or pipe away.

### Upgrades

| Upgrade | Max | Effect |
| --- | --- | --- |
| Speed | 4 | 20% less time per batch each |
| Efficiency | 4 | 15% less energy per batch each, down to a quarter of the base cost |
| Parallel | 3 | One more batch at a time each |
| Muffler | 1 | Silences the press |

Right-click the press with an upgrade to install it on the spot, or hold Shift to install as many as fit.

| Speed Upgrade | Efficiency Upgrade |
| :---: | :---: |
| <img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/recipes/speed.png" width="300" alt="Speed Upgrade recipe"> | <img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/recipes/efficiency.png" width="300" alt="Efficiency Upgrade recipe"> |
| **Parallel Upgrade** | **Muffler Upgrade** |
| <img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/recipes/parallel.png" width="300" alt="Parallel Upgrade recipe"> | <img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/recipes/muffler.png" width="300" alt="Muffler Upgrade recipe"> |

***

## Recipes

| Ammunition Press | Blank Ammo Blueprint |
| :---: | :---: |
| <img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/recipes/press.png" width="300" alt="Ammunition Press recipe"> | <img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/recipes/blueprint.png" width="300" alt="Blank Ammo Blueprint recipe"> |
| **Copy a blueprint** | **Wipe a blueprint** |
| <img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/recipes/copy.png" width="300" alt="Blueprint copy recipe"> | <img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/recipes/wipe.png" width="300" alt="Blueprint wipe recipe"> |
| **Assembler Configuration Card** | |
| <img src="https://raw.githubusercontent.com/iMohammadSawalha/tacz-assembler/master/docs/images/recipes/card.png" width="300" alt="Configuration Card recipe"> | |

The Ammunition Press is built around TACZ's Ammunition Workbench. The upgrade recipes are in the Upgrades section above.

***

## Detailed Feature List

### A Console You Already Know

The machine screen follows the layout of the big tech mods: an energy gauge on the left, side tabs for info, sides, upgrades, stock and redstone, and slots coloured to match their side settings. When the press stops, a warning sign appears on the Info tab and the missing ingredient's slot turns red. Hover the sign to see exactly what's wrong.

### Pick It Up, Put It Down

Breaking the press keeps its stored energy, blueprint, upgrades and settings in the item, and placing it again puts everything back. Any wrench in the common wrench tags works too, including Mekanism's Configurator: right-click to rotate the press, Shift-right-click to pick it up.

### Assembler Configuration Card

Setting up a row of presses? Shift-right-click one with the card to copy its sides, redstone mode and stock limit, then right-click the others to paste.

### Animation and Sound

Behind the glass, copper rides up the lift, two heads stamp it, and the round drops into the output tray, in time with the real batch. The press hums while it works, taps on every stamp and rings a bell when a batch is done. A Muffler Upgrade silences one press, and the client config can silence them all.

### JEI and Jade

JEI gets an Ammunition Press recipe category with the cost of each batch, and clicking the progress arrow in the press opens it. Jade shows what a press is making, its progress or why it stopped, and how much ammo is in stock.

***

## Configuration

Energy costs and upgrade strengths live in `serverconfig/tacz_assembler-server.toml` in each world. Every ammo costs `feBase + fePerIngredient × items` FE, and you can give any ammo an exact price, for example `costOverrides = ["tacz:9mm=800,30"]` for 800 FE over 30 ticks. The energy buffer size is in `config/tacz_assembler-common.toml`, and sounds and side markers can be turned off in `config/tacz_assembler-client.toml`.

## FAQ

**Q. Can I use this mod in my modpack?**
A. Yes. Just credit the mod and link back to this page.

**Q. Does it work with gun packs?**
A. Yes. Any ammo with a Gun Smith Table recipe can be pressed, including ammo added by gun packs.

**Q. Which TACZ versions are supported?**
A. TACZ 1.1.8 and newer. It is tested up to 1.2.0-hotfix.

**Q. Does it need to be installed on the server?**
A. Yes, on both the server and every client.

**Q. Fabric or NeoForge?**
A. Forge 1.20.1 only for now.

**Q. My press stopped. Why?**
A. Hover the warning sign on the Info tab or the progress arrow. It tells you what's missing: power, an ingredient, room in the output, the stock limit or a redstone signal.

***

## Building

You need JDK 17. Dependencies are downloaded automatically.

```sh
./gradlew build
./gradlew runGameTestServer
```

## License

The code is licensed under [GPL-3.0](LICENSE) and the assets under [CC BY-NC-ND 4.0](LICENSE-ASSETS), the same as TACZ.

Found a bug or have an idea? Open an [issue](https://github.com/iMohammadSawalha/tacz-assembler/issues/new/choose). Want to help? See [CONTRIBUTING.md](CONTRIBUTING.md).
