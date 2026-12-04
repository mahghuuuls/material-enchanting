Overhauls the enchanting table with configurable, item-based recipes.

<span style="color:#d6a100">**AI usage disclaimer:** This mod was developed with AI-agent assistance using [this agent workflow](https://github.com/mahghuuuls/minecraft-1.12.2-mod-agent-workflow). The project owner reviewed the work during development.</span>

## Table tabs

The enchanting table has five tabs. **Apply** applies enchantments, **Items** stores recipe materials, **Enchanted Books** stores and searches books, **Disenchant** removes individual enchantments, and **Recipes** lists the pack's material prices.

Enchanting costs no XP and requires no bookshelves. Stored enchanted books work immediately. Material recipes start empty so each pack can set its own prices.

### Apply

Each table holds gear, a plain book, or an enchanted book in one shared slot. It stays there when you close the screen. Anyone using the table can enchant it or take it. If someone swaps the item after you select an enchantment, the table cancels your selection. Nothing is spent. Select a rank again for the new item. Breaking the table drops the item once. Moving the table intact with [Carry On](https://www.curseforge.com/minecraft/mc-mods/carry-on) takes the item with it.

With an item inserted, Apply shows compatible ranks you can pay for from this table. With the slot empty, you can browse funded ranks, including those supplied solely by an archived book. Ranks share a row. The arrows select the rank and the checkmark applies it.

![Sharpness V selected for a plain book, with the material payment chest below the green checkmark](docs/images/enchant.png)

**When both sources are available**, the chest below the checkmark means the table will spend materials and keep the archived book. Clicking the chest changes it to a book. Confirming with the book icon transfers that enchantment from the book and keeps all the materials. A material upgrade costs the full price for its target rank.

Hovering over a rank shows the item and the amount needed. In this example from the recipe guide, Power III costs two emeralds. The red `0/2` means the table has none in storage.

![Power III material tooltip showing an emerald and a red count of zero out of two](docs/images/material-cost.png)

### Items

Each table has 54 shared storage slots. They accept any item and supply the ingredients for material recipes.

![Items tab with diamonds and emeralds in shared storage above the player inventory](docs/images/items.png)

### Enchanted Books

The shared archive holds 216 enchanted books across four pages. Search matches any enchantment on a stored book. A Sharpness V and Looting III book appears under either name.

![Enchanted Books tab with its search field and page controls above the storage slots](docs/images/enchanted-books.png)

A book supplies its exact rank, even without a material recipe. For example, transferring Sharpness V from a **Sharpness V + Looting III** book gives the sword Sharpness V and leaves Looting III on the archived book. Transferring Looting III afterward consumes the book because it was the last enchantment.

### Disenchant

The list shows the enchantments on the item being disenchanted. The minus button removes the selected enchantment for free. Other enchantments stay on the item. Removal destroys the selected enchantment and gives no refund. Removing the last enchantment from an enchanted book leaves a plain book. Curse removal is configurable.

![Disenchant tab with Knockback I selected on a sword and the minus button beside the list](docs/images/disenchant.png)

### Recipes

Recipes keeps the item in the shared slot and shows the configured ranks it can receive, even when the table cannot pay. Its current enchantments, conflicts and the pack's enchantment cap all count. Remove the item to browse every enabled material recipe. In both Recipes and Apply, hovering over a rank shows its ingredients. Counts show available and required quantities: green `8/8` means the ingredient is covered, and red `3/8` means five more are needed. Shift + mouse wheel scrolls a long tooltip.

![Recipes with a sword in the shared slot and Sharpness as its compatible recipe](docs/images/recipes.png)

## Configure material recipes

Start the server or open a single-player world once to generate **`config/materialenchanting/recipes.json`**. Its initial contents are `[]`. Restart the server or reopen the single-player world after editing.

Paste this complete example into the file to add two Efficiency prices and one Unbreaking price:

```json
[
  {
    "enchantment": "minecraft:efficiency",
    "rank": 1,
    "ingredients": [
      { "item": "minecraft:redstone", "count": 2 }
    ]
  },
  {
    "enchantment": "minecraft:efficiency",
    "rank": 3,
    "icon": "minecraft:iron_pickaxe",
    "ingredients": [
      { "item": "minecraft:redstone", "count": 8 },
      { "item": "minecraft:wool", "meta": 14, "count": 1 }
    ]
  },
  {
    "enchantment": "minecraft:unbreaking",
    "rank": 2,
    "ingredients": [
      { "ore": "ingotIron", "count": 4 },
      { "item": "minecraft:wool", "meta": "*", "count": 1 }
    ]
  }
]
```

In this example, Efficiency I costs two redstone dust. Efficiency III costs eight redstone dust and one red wool, on both a plain pickaxe and a pickaxe with Efficiency I. Rank III can be applied directly. Paying for rank I from a stock of eight redstone leaves six, two short of the rank III price.

- **`enchantment` and `rank`**. Use a registered enchantment ID and a positive target rank within the pack's effective maximum. Define each pair once.
- **`ingredients` and `count`**. List at least one ingredient. Use exactly one selector per line (`item` or `ore`) and a positive whole quantity. Every line must be paid in full. One physical item can pay for one line once.
- **`item` and `meta`**. An item ID selects an exact item. Only an `item` line accepts `meta`. Omitted metadata means variant 0. In the example, `14` means red wool and `"*"` accepts any wool color.
- **`ore`**. A Forge Ore Dictionary name accepts items registered under that name. For Unbreaking II, any mix of four qualifying iron ingots pays the ingot line.
- **`icon`**. An optional item ID supplies the icon beside the enchantment for that rank. Efficiency III uses a pickaxe as its icon and charges only redstone and wool. An omitted or unavailable icon uses the violet spark.

## Configure curses and recipe diagnostics

The other settings live in **`config/materialenchanting.cfg`**. Curse removal defaults to **on** and detailed recipe logging defaults to **off**. To protect curses and log rejected recipes while developing a pack, edit the generated sections as follows:

```text
table {
    B:allowCurseRemoval=false
}

catalog {
    B:diagnostics=true
}
```

With curse removal disabled, curses stay on gear and books. An archived curse cannot be transferred because that would remove it from its source book. After restarting the server or reopening the world, check the server log for rejected entries. An invalid recipe is skipped. If two definitions use the same enchantment and rank, both are omitted. If the whole file is unreadable, the Recipes tab reports a configuration error and applications are disabled until the file is fixed. Storage and permitted disenchanting remain available.

## Pack compatibility

- **Only So Many Enchants** sets the limit on distinct enchantments. At a cap of one, a Sharpness I sword can upgrade to Sharpness V. Knockback would add a second enchantment, so the table hides it. The amber **!** badge displays the cap explanation on hover. [Only So Many Enchants](https://www.curseforge.com/minecraft/mc-mods/only-so-many-enchants)
- **Enchantments Control** supplies enabled enchantments and maximum ranks to the table. For example, a pack that raises the Efficiency maximum to VI can define a price for Efficiency VI. A disabled enchantment is excluded from recipes and can still be removed from gear. [Enchantments Control](https://www.curseforge.com/minecraft/mc-mods/enchantments-control)
- **Enchantment Descriptions** adds its description to the enchantment tooltip when present on the client. [Enchantment Descriptions](https://www.curseforge.com/minecraft/mc-mods/enchantment-descriptions)
- The table respects item eligibility changes, including Thorns on a shield with **Inspirations**. It also works with **No Vanilla XP** because enchanting uses no experience. [Inspirations](https://www.curseforge.com/minecraft/mc-mods/inspirations) / [No Vanilla XP](https://www.curseforge.com/minecraft/mc-mods/no-vanilla-xp)

## Installation

Install Material Enchanting on the server and each client. The supported runtime is Cleanroom for Minecraft 1.12.2. The mod requires MixinBooter 12.1 or later. Cleanroom 0.7.17-alpha supplies it. [MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixin-booter)
