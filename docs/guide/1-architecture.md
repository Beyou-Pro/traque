# 1. Architecture

## Trois idées qui expliquent tout

**1. Le serveur décide, le client anticipe.** Attendre la réponse du serveur à chaque clic rendrait le combat mou. Le
client lance donc l'attaque tout de suite, puis envoie sa demande. Le serveur applique les mêmes règles et répond. S'il
refuse, le client revient à l'état réel. Les dégâts, eux, ne sont calculés que par le serveur.

**2. Les règles sont du Java pur.** Les paquets `rules` n'importent aucune classe Minecraft. Client et serveur appellent les
mêmes fonctions, et on les teste en quelques millisecondes. **Presque tous les chiffres du jeu sont là.**

**3. L'état est immuable.** `CombatState` est un `record`. Une règle ne le modifie jamais : elle en renvoie un nouveau, ou
**la même instance** pour dire « refusé ». C'est pour cela que le code compare avec `==` :

```java
CombatState next = CombatRules.tryStart(state, action);
if (next == state) return; // refusé
```

## Qui fait quoi

| Rôle | Serveur ou commun | Client |
|---|---|---|
| État et tick | [Combat](../../src/main/java/dev/wyverncraft/combat/Combat.java) | [ClientCombat](../../src/main/java/dev/wyverncraft/client/ClientCombat.java) |
| Partie visée | [Aims](../../src/main/java/dev/wyverncraft/combat/Aims.java) | [ClientAims](../../src/main/java/dev/wyverncraft/client/aim/ClientAims.java), [PartWheel](../../src/main/java/dev/wyverncraft/client/aim/PartWheel.java) |
| Attaques | [Swings](../../src/main/java/dev/wyverncraft/combat/Swings.java) | [ClientSwings](../../src/main/java/dev/wyverncraft/client/ClientSwings.java) |
| Ce que chaque famille d'armes sait faire | [WeaponFamilies](../../src/main/java/dev/wyverncraft/api/WeaponFamilies.java) | [WeaponLooks](../../src/main/java/dev/wyverncraft/client/WeaponLooks.java) |
| Roulade | [Rolls](../../src/main/java/dev/wyverncraft/combat/Rolls.java) | [ClientRolls](../../src/main/java/dev/wyverncraft/client/ClientRolls.java) |
| Garde | [Guards](../../src/main/java/dev/wyverncraft/combat/Guards.java) | dans `ClientSwings` |
| Mise au sol | [Knockdowns](../../src/main/java/dev/wyverncraft/combat/Knockdowns.java) | dans `ClientCombat` |
| Mémoire des touches | | [ClientActions](../../src/main/java/dev/wyverncraft/client/ClientActions.java) |
| Sons et particules des coups | [SwingEffects](../../src/main/java/dev/wyverncraft/combat/SwingEffects.java) | [ElementEffects](../../src/main/java/dev/wyverncraft/client/ElementEffects.java) |
| Arme et armure équipées | [Equipment](../../src/main/java/dev/wyverncraft/equipment/Equipment.java) | [ShownHands](../../src/main/java/dev/wyverncraft/client/ShownHands.java) |
| Dégâts reçus par un joueur | [HarmTaken](../../src/main/java/dev/wyverncraft/harm/HarmTaken.java) | [EquipmentTooltip](../../src/main/java/dev/wyverncraft/client/EquipmentTooltip.java) |
| Vie rouge, repas, usure de l'endurance | [Recovery](../../src/main/java/dev/wyverncraft/vitals/Recovery.java) | [HuntingBars](../../src/main/java/dev/wyverncraft/client/HuntingBars.java) |
| Talents à condition | [Skills](../../src/main/java/dev/wyverncraft/armour/Skills.java) | [SkillMarks](../../src/main/java/dev/wyverncraft/client/SkillMarks.java), [SkillsScreen](../../src/main/java/dev/wyverncraft/client/SkillsScreen.java) |
| Soins, nourriture et effets, selon les talents | [Remedies](../../src/main/java/dev/wyverncraft/vitals/Remedies.java) | |
| Forge | [ForgeMenu](../../src/main/java/dev/wyverncraft/forge/ForgeMenu.java) | [ForgeScreen](../../src/main/java/dev/wyverncraft/client/forge/ForgeScreen.java) |
| Interdictions, arme sortie | [WeaponRestrictions](../../src/main/java/dev/wyverncraft/combat/WeaponRestrictions.java) | [HotbarLock](../../src/main/java/dev/wyverncraft/client/HotbarLock.java) |

## Où vit l'état

Des « attachments » NeoForge, déclarés dans [HunterData](../../src/main/java/dev/wyverncraft/HunterData.java), accrochent des données à
chaque joueur. `EQUIPMENT`, `VITALS` et l'endurance de `COMBAT` sont sauvegardés. Quitter le jeu range l'arme, mais elle reste
équipée, comme l'armure.

| Attachment | Contenu |
|---|---|
| `EQUIPMENT` | l'arme, la ceinture et le talisman, plus les anciennes pièces qui attendent une place ; à lire avec `Equipment.weapon(player)`, jamais nulle, vide sans arme. Le reste de l'armure est dans les cases de Minecraft |
| `WORN` | le dernier total de l'armure et des talents ; à lire avec `Armour.worn(player)`, qui ne recalcule que si quelque chose a changé |
| `SKILL_TIMERS` | les `SkillTimers` : ce que le joueur a gagné pour ses talents, et le temps qui reste ; à lire avec `Skills.now(player)`. Perdu à la mort |
| `COMBAT` | le `CombatState` ; à lire avec `Combat.get(player)` |
| `VITALS` | les `Vitals` : vie rouge, repas, chasse ; à lire avec `Recovery.get(player)`. La vie elle-même reste celle de Minecraft |
| `SWING` | l'attaque ou la garde en cours : direction verrouillée, partie visée au départ, cibles déjà touchées, dernier blocage, usure déjà comptée |
| `AIM` | la partie visée ; à lire avec `Aims.of(player)`, qui renvoie `null` dès qu'elle ne vaut plus rien |
| `ROLL_DIRECTION` | la direction de la dernière roulade |
| `Forge.WISHES` | la wishlist ; sauvegardée sous son ancien nom, `pinned_recipe` |

L'arme, elle, porte ses données dans des composants d'objet (voir [Dégâts](3-degats.md)).

## Le trajet d'un clic

Exemple : arme sortie, clic gauche maintenu puis relâché, une créature devant.

1. **Client, avant le tick.** `ClientSwings.onBeforeTick` prend le clic avant Minecraft et appelle `ClientActions.pressLeft`.
2. **Client, fin du tick.** `ClientActions.onClientTick` retient l'envie (`wanted`) jusqu'à 8 ticks. Dès que la posture le
   permet, il appelle `ClientSwings.tryStart`.
3. **Anticipation.** `tryStart` demande le nouvel état à `Swings.start`, le stocke, joue l'animation et envoie un
   `AttackRequest(PRIMARY, yaw)`.
4. **Serveur.** `Swings.answer` refait le même calcul avec son propre état, puis répond toujours par **un seul**
   `AttackAnswer`. S'il accepte, il prévient aussi les joueurs autour avec `StanceChanged`.
5. **Relâchement.** Même chemin avec `RELEASE`. `CombatRules` passe de `CHARGING` à `ATTACKING`. Le niveau de charge retenu est
   celui calculé par le serveur.
6. **Pendant l'attaque.** À chaque tick, `Combat.tick` fait avancer l'état puis appelle `Swings.tick`. Durant les ticks qui
   frappent, `Swings.strike` suit le trajet de la lame et cherche ce qu'elle touche.
7. **Impact.** `Strike.of` calcule les dégâts, `Swings.hurt` les inflige, `Swings.wear` use le tranchant.
8. **Retour.** L'attaquant reçoit `Impact` (secousse de caméra). Les joueurs proches reçoivent `ElementImpact` si un élément a
   fait effet, et `DamageShown` si la cible est un mannequin.

## Les messages réseau

Enregistrés dans [WyverncraftNetwork](../../src/main/java/dev/wyverncraft/net/WyverncraftNetwork.java), sauf les deux derniers, dans
[TrainingDummies](../../src/main/java/dev/wyverncraft/dummy/TrainingDummies.java), et ceux de la [Forge](10-forge.md).

| Message | Sens | Rôle |
|---|---|---|
| `DrawRequest` | client vers serveur | dégainer ou rengainer |
| `AttackRequest` | client vers serveur | un bouton pressé ou relâché, et la direction |
| `AimRequest` | client vers serveur | la créature et la partie visées, ou rien |
| `RollRequest` | client vers serveur | rouler dans cette direction |
| `AttackAnswer` | serveur vers le demandeur | accepté ou non, l'état réel et la direction de l'attaque |
| `RollStarted`, `RollRefused` | serveur vers clients, vers le demandeur | réponse à une roulade |
| `StanceChanged` | serveur vers clients | nouvelle posture d'un joueur |
| `EquipmentChanged` | serveur vers clients | ce qu'un joueur porte dans un emplacement, ou la même arme après usure |
| `GuardHit` | serveur vers clients | la garde a encaissé un coup |
| `StaminaChanged` | serveur vers le joueur | son endurance a changé sans action : ration, repas, longue chasse |
| `VitalsChanged` | serveur vers le joueur | sa vie rouge et le temps de son repas |
| `SkillTimersChanged` | serveur vers le joueur | une condition de ses talents commence, recommence ou finit |
| `Impact` | serveur vers l'attaquant | son coup a touché |
| `ElementImpact` | serveur vers les joueurs proches | particules d'élément |
| `DamageShown` | serveur vers clients | chiffres au-dessus d'un mannequin |
| `SparringChanged` | serveur vers clients | le mannequin de combat s'éveille, attaque ou s'endort |

**La règle « une demande, une réponse ».** Le client compte les demandes d'attaque et de roulade sans réponse
(`ClientActions.unanswered`). Tant qu'il en reste, il ignore les `StanceChanged` qui le concernent, car ils décrivent un état
plus ancien que ce qu'il anticipe. Une demande laissée sans réponse le bloquerait dans cet état. Seule exception : la mise au
sol, qui passe toujours. `DrawRequest` n'est pas compté : dégainer n'est pas anticipé.

## Les horloges

- Les deux côtés font avancer l'état avec la même fonction, `CombatRules.tick`. L'endurance remonte donc sans message, et le temps
  restant des talents descend de même.
- Elles peuvent se décaler d'un tick ou deux. Le client attend donc `REST_TICKS` (2) avant d'enchaîner.
- Pour les **autres** joueurs, le client ne fait avancer que les charges et la chute. Le serveur annonce tout le reste.

## Les déplacements

Dans Minecraft, chaque client déplace son propre joueur. L'avancée d'une attaque, la roulade et la chute sont donc appliquées
par le client du joueur (`Swings.push`, `Rolls.push`, `Knockdowns.push`). Le serveur garde les dégâts et l'invulnérabilité.
