# Equipment (0.6.0, armour in 0.8.0, single grid in 0.10.0)

A hunter wears a weapon in a slot of its own, apart from the hotbar. The belt and
the talisman have such a slot too, with the same rules; the other pieces of armour go in those of the game: see `armour-contract.md`.
This page is about the weapon.

## The weapon slot

- One stack, only a weapon: an item in the tag of a weapon family (`wyverncraft:greatswords` is ours). No other mod is needed.
- Shown in the player's inventory, survival and creative, with an outline of a great sword when empty: above the off hand in
  survival, beside it in creative. Clicks, shift-click,
  number keys and dragging work as with an armour slot.
- Right click with a great sword in the main hand, not aiming at something that reacts: puts it in the slot; the one that was
  there comes to the hand. Its tooltip says so while it is not equipped.
- Saved with the player. On death it drops, or stays with keepInventory, as armour does. `/clear`, curse of vanishing and
  leaving the End behave as for armour.
- The players around know which weapon it is, with its components.

## Only the equipped weapon fights

- "The weapon" is the one in the slot, everywhere: fighting, statistics, element, sharpness and wear, look on the back.
  A great sword in the hotbar or in the hand is luggage: no blow, no guard, not on the back.
- Weapon on the back: the hotbar and both hands work exactly as in the vanilla game, mining and hitting included.
- Drawing: guard key (R), whatever is in the hand. Left click also draws, as before, when the main hand is empty and no block
  is aimed at. A held left button still goes on into the charge.
- Weapon out: it is what the hand holds, for everyone, and the item of the hotbar is put aside, neither seen nor usable. The
  hotbar is locked: wheel, number keys, swap hands, drop and pick block do nothing. A server that receives a change of
  slot meanwhile sends the slot back, without putting the weapon away. The only way back to the items is to sheathe (E).
- Knocked down with the weapon on the back: the hotbar is not locked, but nothing can be used, as now.
- Rolling with the weapon on the back needs an equipped weapon, as it needed one in the hand.
- While it is out, the weapon cannot be taken out of the slot nor replaced by hand: that would be faster than sheathing.
  Broken, or changed by a command: put away at once, no swing lands.

## Whetstone

- Main hand or off hand, weapon on the back, hold right click: sharpens the equipped weapon, and only it. Nothing to sharpen
  without an equipped or worn weapon.
- The gesture shows the equipped weapon in the other hand.

## Head-up display

- The sharpness gauge shows as long as a weapon is equipped. Hotbar locked: its frame is dimmed, so that it is understood.

## Worlds of earlier versions

- Nothing to convert: great swords stay where they are and can be equipped.
