# Aiming and camera contract

What the player gets when they choose a part of a creature, and from where they see the hunt. The numbers are in `combat/rules/Aiming` and
`client/rules`, plain Java. All shapes and texts are original to Wyverncraft.

## The wheel (V, "Aim at a part")

- V held: the wheel opens on the left of the hunter, the view stands still, the mouse chooses. The fight goes on: walking, rolling and striking work.
  V released: the part is aimed at. A press of less than 250 ms that chose nothing: nothing is aimed at any more.
- Which creature: within 24 blocks, one in view first, then the closest; the one already aimed at is kept until another is 3 times closer.
  None: a line above the hotbar, no wheel.
- The parts and their places come from the creature: `CreaturePart.Owner.wheel()`, a list of `WheelPart` with a name, an angle and what becomes of
  it. One in the middle at most, any number around; each sector goes halfway to its neighbours. Corvalith: body in the middle, head at the
  top, right leg on the right, tail at the bottom, left leg on the left. Sparring dummy: body, head, two arms. The training dummy has no parts.
- Under each name: broken or severed, else "can be cut", else tender (60 and up), medium or hard (40 and under) for the damage type of the
  weapon worn. Clients therefore receive the hit zones.
- The mouse only counts from the moment the wheel opens, at the sensitivity of the player: 14 pixels of dead zone for the middle, 42 at most.
  Until it has moved, the part already aimed at, or the last one chosen on that kind of creature, is the chosen one.
- It fits GUI scales 1 to 4 and a 640 by 480 window.

## What is aimed at

- Kept until a short press, the death or disappearance of the creature, or 32 blocks. It shows as a yellow frame of nearly constant size on the
  part, dimmer behind something, and by its name at the top right.
- An attack that starts within 8 blocks of the part goes towards it, wherever the camera looks. Further, it goes where the player looks.
  The way is chosen when the attack starts, or when a charge is let go, and does not change afterwards.
- One swing still hurts a creature once. If the blade can meet the aimed part at any moment of that swing, that is the part it hurts, even when
  it meets another one first. Otherwise the other part is hurt as without aiming.
- Nothing more is within reach: same blade, same walls, same allies. An attack that carries the hunter forward stops 1 block before the part.
- Blows only turn sideways. In the tests every part of the smallest, ordinary and largest Corvalith can be hit from 8 sides without more.
- Without a part aimed at, nothing changes.
- The client says what it aims at (`AimRequest`) and predicts the way of its attacks. The server checks the creature, the part and the distance
  (4 blocks of tolerance), computes the way itself, and answers with it.

## The camera

- It replaces the back third person of the game (F5). The first person and the front view are untouched, and so is everything while
  sleeping, in spectator mode or looking through another entity.
- Three views: Shoulder 3 blocks behind and 0.5 above; Hunt, the default, 5 and 1.4; Wide 7.5 and 3, centred. The first two stand 1.1 block
  to the side.
- Then, one by one: distance 2 to 10, height 0 to 3, side 3 to the left to 3 to the right, field of view as the game or 60 to 110, active always (the default since 0.16.0) or only with the weapon out, whether
  drawing changes the view, follow the aimed part no / softly / locked. They apply at once and are kept in `config/wyverncraft-client.toml`.
- Drawing switches to it, sheathing gives back the view the player had. A press on F5 meanwhile wins until the next draw.
- The change takes about a third of a second, at any frame rate. The turn of the view itself is never delayed.
- Never through a wall: it comes closer at once and goes back softly. With less than 2.2 blocks behind the hunter, it also rises over the head, up to 1.4
  blocks above the eyes. The hunter is not drawn when the camera is within 0.35 block of the body.
- In this view a small white point shows what the eyes look at, which is what the use key acts on. With the weapon out, only on a door, a
  chest, a button...
- Following softly: once the mouse has been still for 0.4 s, at most 60 degrees per second, and not when the part is within 4 degrees of the middle.
  Locked: the view stays on the part, the mouse only shifts it by 20 degrees sideways and 12 up or down.

| Key | Does |
|---|---|
| V | the wheel |
| B | the other shoulder |
| F6 | the settings, also in the list of mods |

All three can be rebound. No default key of the game uses them alone.
