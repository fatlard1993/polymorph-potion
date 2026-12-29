# Polymorph Potion - Development Guide

For what the mod is and how it plays, see [README.md](README.md).

## Installation

Install server-side alongside its declared dependencies (see `fabric.mod.json`); connecting clients need only Pandorical. Version targets live in `gradle.properties` (Minecraft, loader, Fabric API) and `fabric.mod.json` (Java, Pandorical).

## Building from Source

Polymorph Potion builds against Pandorical's live source, not a published artifact: `settings.gradle` includes `../pandorical`. Clone the two side by side or the build fails before it starts.

```bash
git clone https://github.com/fatlard1993/pandorical.git
git clone https://github.com/fatlard1993/polymorph-potion.git
cd polymorph-potion
./gradlew build
```

The built jar will be in `build/libs/`.

## How it works

The player rides a `Seat`, an empty display entity kept where it puts their eyes at the mob's, and is scaled to match. The mob is not sent to them, and they are not sent to anybody else, so everybody sees one of the two. They are not told of a disguise of their own either: the game stops with "Expected an AvatarRenderState for the local player" when its own player is drawn as anything else. Look and movement keys reach the server from any client while it rides something, so no client code is needed; the client's block and entity reach are nought meanwhile, so that every click arrives as a click on nothing and is the mob's.

`Steering` replaces the mob's thinking for as long as it is controlled, and only its thinking: it tells the mob's own move control where to go, and everything after that is the mob's. Swimmers' move controls, bats and phantoms follow a path or a plan of their own and take no such telling, so those are pushed at their own pace.

The body is a mannequin in the sleeping pose, and Pandorical's bodies draw the fall that ends as it. The game gives a sleeper a hitbox the size of their feet: `Body` has a longer one on the server, which is what arrows, mobs and fire meet, and three `Hold`s along it, vanilla interaction entities, for players to hit, since it is their own game that decides what they aim at.

What a drink turns somebody into is written on the bottle, and so are its words and that it can be drunk: a client's stand-in for the item knows none of it. A brewing recipe has one fixed output, so `BrewingRecipeMixin` writes the bottle.

Ending always goes through `Controls.end`. A new way for it to end is a new `Ending` there, not a second way out.

## Key files

| File | What it holds |
|---|---|
| `Controls` | everybody who is a mob now: the start, the tick, the one way out, and what the mixins ask |
| `Control` | one of them: what the player sees, and what is put back |
| `Steering` | the mob's thinking while it is controlled |
| `Moves` | what left and right click do, kind by kind |
| `PolymorphPotionItem`, `ThrownPolymorph` | the potion to throw, and who is in its splash |
| `PolymorphDrinkItem` | the potion to drink, and the mob made for it |
| `Refusals`, `Neighbours` | who may not be had, and what the suite's other mods say of a mob |
| `Body`, `Seat`, `Aim` | the player's own body, what they ride, and a place for a mob to aim at |
| `Away` | where a player's body or a pet belongs, saved, and found again after a crash |
| `PolymorphDream` | the dream: whom to visit, as what, and the word afterwards |

## Tests

```
./gradlew runGameTest
xvfb-run -a -s "-screen 0 2048x1152x24" ./gradlew runClientGameTest -Ppictures
```

`Being`, `Drinking`, `Refusing`, `Ending` and `Dreaming` run on a headless server, where a player's keys are set and not pressed. `Showcase` is the one with a real client: it throws the potion, walks the fox, clicks and lets go with real keys, checks what the client is shown, and takes the readme's picture, `screenshots/fox`, processed with `mc-shots`.
