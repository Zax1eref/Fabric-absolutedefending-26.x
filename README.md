# The Absolute Defending

A Fabric mod for Minecraft 26.3. Nothing hurts you twice in the same way: your body studies what harms it, forms armor against it, strikes back with it and sheds it when the danger is over.

It is the big brother of Adaptive Defender, where resistance grows slowly and stays. Here it comes within seconds, can be seen on your body, and goes away again.

## The four stages

1. **Exposure.** The first hit of every threat hurts in full.
2. **Study.** Your body needs 5 seconds to understand a new threat. Pain speeds that up: every health point counts for half a second. Then armor of black steel and light flies together on your body, and the threat does **half** the damage.
3. **Escalation.** If the threat goes on, the armor grows. After every 10 damage it faces you take **a fifth**, then **nothing**. From then on you absorb the damage (up to 20): the light on your armor runs faster and turns white. Your next hit gives it back, together with the power of every threat you have mastered.
4. **Reversion.** One minute without the threat and your body sheds the armor. It remembers, though: next time one second is enough, and the armor comes back as strong as it was.

Death takes the armor but not the memory, and whatever killed you is remembered too. Leaving the game sheds the armor as well.

## What your body can form

Every mutation starts with a suit that covers your chest, then your arms and legs, and at the third level your head with a helmet. Each threat adds pieces of its own, in the color of its own light. All of them fit together, and then the suit goes through all their colors.

| Threat | Armor | Light | Also | Your hit when mastered |
|---|---|---|---|---|
| Blows, falling blocks, thorns | Bastion plates with blades | White | Less knockback | |
| Projectiles | Guardian shields that circle around you | Red | Mastered: they fly back to the shooter | |
| Fire and lava | Flame thrusters and a burning crest | Orange | You burn for a shorter time | Sets on fire |
| Cold | Ice spines | Pale blue | | Freezes and slows |
| Blasts | A blast shell with two launchers | Amber | Less knockback from blasts | Explodes, without breaking blocks |
| Falls | Recoil blades on the legs | Green | You jump higher | Throws into the air |
| Airlessness: drowning, suffocation | A breather and fins of light | Turquoise | You swim faster | Weakens |
| Toxins: poison, wither, magic | Venom blades and a stinger tail | Lime | | Withers |
| Lightning | Storm rods floating behind your back | Blue | You run faster | Calls lightning |
| Sound: the warden's boom | Resonators that send out rings | Pink | | Sonic boom |
| Hunger | A reactor core, a coat and claws | Crimson | | Feeds you |
| The void | Wings of light | Violet | It lifts you out and lets you glide | Lifts up |
| Anything else | A crown of blades | Gold | | |

Every level makes you a little bigger, up to a tenth. You still fit through doors.

## Commands

- `/absolute` shows what your body has formed and what it remembers.
- `/absolute reset` makes it forget everything. Operators can add players.
- `/absolute grow <threat> <level>` forms armor at once, for operators.

## For mod and data pack makers

The damage type tags `#absolute-defending:<threat>` decide what belongs to a threat. Damage types without a tag count as projectiles, blows or the unknown, depending on what they come from. Nothing can be done against `#absolute-defending:ignored`, which holds `/kill`.

## Installing

Needs Fabric Loader 0.20.1 or newer, Fabric API and Java 25. Install it on the server and on the clients: players without it are protected too, but cannot see the armor.

## Building

`gradlew build` puts the mod into `build/libs` and plays through its tests on a server without a window. `python tools/textures.py` draws all textures again.
