# Enchanting recipes

Start the server or open a single-player world once to create `config/materialenchanting/recipes.json`. It starts as an empty JSON array. Edit the server's copy, then restart the server or close and reopen the single-player world.

The following example enables Efficiency III for eight redstone dust and one red wool. Replace the file contents with the example to enable it.

```json
[
  {
    "enchantment": "minecraft:efficiency",
    "rank": 3,
    "icon": "minecraft:iron_pickaxe",
    "ingredients": [
      { "item": "minecraft:redstone", "count": 8 },
      { "item": "minecraft:wool", "meta": 14, "count": 1 }
    ]
  }
]
```

Use a registered enchantment ID, one positive target rank up to the pack's maximum, and at least one ingredient. Each enchantment and rank pair can have one price. Specify the full quantity for that rank even when upgrading from a lower one. Every ingredient line must be satisfied from the 54 Items slots in the table. Its four-page Enchanted Books archive is shared storage and never contributes ingredients.

- The optional `icon` field takes an item registry ID for this enchantment and rank. The list uses the violet spark when the icon is omitted or unavailable. The icon adds no ingredient to the recipe.
- An `item` ingredient takes a registry ID. Omitted `meta` means variant 0. Use a numeric metadata value for a specific variant, or `"meta": "*"` for any variant of that item.
- An `ore` ingredient takes a Forge Ore Dictionary name, for example `{ "ore": "ingotCopper", "count": 8 }`. Qualifying stacks from different mods count toward the same cost.
- Use a positive whole number for each `count`. A stack unit can pay for one ingredient line once.

An invalid definition is omitted. Duplicate definitions of the same enchantment and rank are all omitted. A file that cannot be parsed disables applications. Enable `catalog.diagnostics` in `config/materialenchanting.cfg` and restart to see entry-specific reasons in the server log.

With an item in the shared equipment slot, Apply shows compatible ranks available from stored materials or an enchanted book in the archive. A book supplies its exact rank even if the pack has no recipe for it. When both sources are available, the chest below Apply means materials. Click it to switch to the book, then confirm. Other enchantments stay on the archived book. Transferring its last enchantment consumes the archived book. Removing the last enchantment from a book on the Disenchant tab leaves a plain book. Recipes lists compatible configured ranks for the inserted item regardless of stock. With the slot empty, Recipes lists the full enabled catalog and Apply shows ranks funded by the table's materials or archive.

To protect curses from the Disenchant tab, set `table.allowCurseRemoval` to `false` in `config/materialenchanting.cfg`. It defaults to `true`. Removing an enchantment does not refund its price.
