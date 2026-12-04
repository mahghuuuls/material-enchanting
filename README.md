# Material Enchanting

Overhauls the enchanting table with configurable, item-based recipes. Enchantments cost stored materials or an enchantment from a stored book. The table works without XP or bookshelves.

## Pack configuration

The mod ships with an empty material recipe list. Open a world or start the server once, then edit `config/materialenchanting/recipes.json` and reopen the world or restart the server. Each recipe sets the full price for one enchantment rank. Archived books can supply their own ranks even with an empty recipe list. [Recipe format and example](docs/recipes.md)

## Multiplayer

Install Material Enchanting on the server and each client. Each table stores one piece of equipment alongside its materials and enchanted books. Anyone using the table can enchant or withdraw that item after the player who inserted it leaves. Breaking the table drops the stored equipment. Moving the table intact with Carry On takes the equipment with it.

The supported runtime is Cleanroom. Requires MixinBooter 12.1 or later. Cleanroom 0.7.17-alpha supplies it. [MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixin-booter)

## License

[MIT](LICENSE)
