# Witherose (Fabric, Minecraft 1.21.11)

## 1. Build the .jar (pick one)
**On your computer:** install JDK 21 (adoptium.net), unzip, open a terminal in this folder.
- Windows: `.\gradlew.bat build`
- Mac/Linux: `chmod +x gradlew && ./gradlew build`

The first build takes a while. Your mod is `build/libs/witherose-1.0.0.jar` (NOT the `-sources` one).

**In the browser:** create a GitHub repository, upload everything in this folder, open the Actions tab,
run "Build mod", then download `witherose-jar`. If the hidden `.github` folder did not upload, add the
file `.github/workflows/build.yml` by hand with "Add file > Create new file".

## 2. Add it to the Modrinth App
1. Create an instance: Minecraft 1.21.11, loader Fabric.
2. In the instance, add **Fabric API** from Modrinth.
3. Add content from file and choose the jar.
4. Create a world with **Allow Commands: ON**.

## 3. Play
`/witherose` gives the rose. Right-click it for the menu.

| Feature | How it works |
|---|---|
| +30 hearts, regen, saturation | While the rose is anywhere in your inventory |
| Totem | Hold it in either hand; it pops and is used up |
| Sword ally | Crit hops and shadow blink |
| Elytra mace ally | Launch, soul-fire wings, mace dive |
| Cart ally | Warning ring, then a blast that breaks no blocks |
| Echo ally | Copies the armor and weapon you last died with (forgotten on restart) |
| Healing | Allies heal below half health |
| Horde | Zombies, skeletons, wither skeletons |
| Vine Burst | Damage, wither and slowness within 8 blocks, 10s cooldown |

Orders: **follow** and **defend** fight whoever hurts you; **attack** also goes after what you hit and
nearby monsters; **stay** holds position. Limit: 4 allies. They stay in the dimension where you summoned them.
