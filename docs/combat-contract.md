# Combat contract (draw, sheathe, roll)

- `combat/rules` is plain Java. Its public signatures are shared: do not change them alone.
- The server owns the state. Clients send a request, the server answers with the new stance.
- DRAW: from SHEATHED only. DRAWING lasts 8 ticks, then DRAWN.
- SHEATHE: from DRAWN only. SHEATHING lasts 16 ticks, then SHEATHED.
- ROLL: from SHEATHED, DRAWN or SHEATHING, costs 25 stamina, refused if there is less.
  ROLLING lasts 12 ticks, then DRAWN if `armed`, else SHEATHED. A roll out of SHEATHING keeps the weapon out.
- Invulnerable while ROLLING with 2 <= ticks <= 6.
- Stamina: full regeneration in 80 ticks, paused while ROLLING, never outside 0..100.
- Speed x0.6, no sprint and no item use in every stance except SHEATHED. ROLLING moves the player itself.
- Changing the held item away from the weapon returns to SHEATHED at once.
- Animation ids: `traque:great_sword_draw`, `_sheathe`, `_idle`, `_walk`, `traque:roll` (weapon on the back) and `traque:roll_armed`.
- Training dummy: entity and item `traque:training_dummy`.
- Item id: `traque:hunters_greatsword`. All names, shapes, textures and motions are original to Traque.
