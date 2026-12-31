package com.minelittlepony.unicopia.datagen.providers.tag;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import com.minelittlepony.unicopia.Race;
import com.minelittlepony.unicopia.UConventionalTags;
import com.minelittlepony.unicopia.UTags;
import com.minelittlepony.unicopia.block.UBlocks;
import com.minelittlepony.unicopia.datagen.Datagen;
import com.minelittlepony.unicopia.datagen.DatagenItemTagsRegistry;
import com.minelittlepony.unicopia.datagen.FarmersDelightContent;
import com.minelittlepony.unicopia.datagen.ItemFamilies;
import com.minelittlepony.unicopia.datagen.UBlockFamilies;
import com.minelittlepony.unicopia.item.BedsheetsItem;
import com.minelittlepony.unicopia.item.UItems;
import com.minelittlepony.unicopia.server.world.UTreeGen;

import net.fabricmc.fabric.api.datagen.v1.FabricDataOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagProvider;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.block.Block;
import net.minecraft.data.family.BlockFamily;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagBuilder;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;

public class UItemTagProvider extends FabricTagProvider.ItemTagProvider {


    private final UBlockTagProvider blockTagProvider;

    private final DatagenItemTagsRegistry tagRegistry;

    public UItemTagProvider(FabricDataOutput output, CompletableFuture<RegistryWrapper.WrapperLookup> registriesFuture, UBlockTagProvider blockTagProvider) {
        super(output, registriesFuture, blockTagProvider);
        this.blockTagProvider = blockTagProvider;
        this.tagRegistry = new DatagenItemTagsRegistry(output, getTagLookupFuture());
    }

    public DatagenItemTagsRegistry getTagRegistry() {
        return tagRegistry;
    }

    @Override
    protected TagBuilder getTagBuilder(TagKey<Item> tag) {
        return tagRegistry.register(tag, super.getTagBuilder(tag));
    }

    @Override
    public void copy(TagKey<Block> blockTag, TagKey<Item> itemTag) {
        TagBuilder blockTagBuilder = Objects.requireNonNull(blockTagProvider, "Pass Block tag provider via constructor to use copy").getTagBuilder(blockTag);
        TagBuilder itemTagBuilder = getTagBuilder(itemTag);
        blockTagBuilder.build().forEach(entry -> {
            if (entry.canAdd(Registries.ITEM::containsId, tagId -> getTagBuilder(TagKey.of(RegistryKeys.ITEM, tagId)) != null)) {
                itemTagBuilder.add(entry);
            } else {
                Datagen.LOGGER.warn("Cannot copy missing entry {} to item tag {}", entry, itemTag.id());
            }
        });
    }

    @Override
    protected void configure(WrapperLookup arg) {
        copyBlockTags();
        exportConventionalTags();
        valueLookupBuilder(ItemTags.BOOKSHELF_BOOKS).add(UItems.SPELLBOOK);
        valueLookupBuilder(ItemTags.BEDS).add(UItems.CLOTH_BED, UItems.CLOUD_BED);

        valueLookupBuilder(ItemTags.CHEST_BOATS).add(UItems.PALM_CHEST_BOAT);
        valueLookupBuilder(ItemTags.BOATS).add(UItems.PALM_BOAT);
        valueLookupBuilder(ItemTags.CREEPER_DROP_MUSIC_DISCS).add(UItems.MUSIC_DISC_CRUSADE, UItems.MUSIC_DISC_FUNK, UItems.MUSIC_DISC_PET, UItems.MUSIC_DISC_POPULAR);

        valueLookupBuilder(ItemTags.SIGNS).add(UBlocks.PALM_SIGN.asItem());
        valueLookupBuilder(ItemTags.HANGING_SIGNS).add(UBlocks.PALM_HANGING_SIGN.asItem());

        valueLookupBuilder(UTags.Items.HORSE_SHOES).add(ItemFamilies.HORSE_SHOES);
        valueLookupBuilder(UTags.Items.POLEARMS).add(ItemFamilies.POLEARMS);

        valueLookupBuilder(UTags.Items.BASKETS).add(ItemFamilies.BASKETS);
        valueLookupBuilder(UTags.Items.BADGES).add(Race.REGISTRY.stream()
                .map(race -> race.getId().withPath(p -> p + "_badge"))
                .flatMap(id -> Registries.ITEM.getOptionalValue(id).stream())
                .toArray(Item[]::new));
        valueLookupBuilder(UTags.Items.WOOL_BED_SHEETS).add(BedsheetsItem.ITEMS.values().stream().filter(sheet -> sheet != UItems.KELP_BED_SHEETS).toArray(Item[]::new));
        valueLookupBuilder(UTags.Items.BED_SHEETS).forceAddTag(UTags.Items.WOOL_BED_SHEETS).add(UItems.KELP_BED_SHEETS);
        valueLookupBuilder(UTags.Items.APPLE_SEEDS).add(UItems.GREEN_APPLE_SEEDS, UItems.SWEET_APPLE_SEEDS, UItems.SOUR_APPLE_SEEDS);
        valueLookupBuilder(ConventionalItemTags.SEEDS).forceAddTag(UTags.Items.APPLE_SEEDS);
        valueLookupBuilder(UTags.Items.MAGIC_FEATHERS).add(UItems.PEGASUS_FEATHER, UItems.GRYPHON_FEATHER);
        valueLookupBuilder(ConventionalItemTags.FEATHERS).forceAddTag(UTags.Items.MAGIC_FEATHERS);
        valueLookupBuilder(UTags.Items.FRESH_APPLES).add(Items.APPLE, UItems.GREEN_APPLE, UItems.SWEET_APPLE, UItems.SOUR_APPLE);
        valueLookupBuilder(UTags.Items.CLOUD_JARS).add(UItems.RAIN_CLOUD_JAR, UItems.STORM_CLOUD_JAR);
        valueLookupBuilder(UTags.Items.PIES).add(UItems.APPLE_PIE, UItems.APPLE_PIE_HOOF);

        // technical tags
        valueLookupBuilder(ItemTags.VILLAGER_PLANTABLE_SEEDS).addTag(UTags.Items.APPLE_SEEDS);
        valueLookupBuilder(UTags.Items.CAN_CUT_PIE).forceAddTag(ConventionalItemTags.SHEAR_TOOLS).addOptionalTag(UConventionalTags.Items.TOOL_KNIVES);
        valueLookupBuilder(UTags.Items.COOLS_OFF_KIRINS).add(Items.MELON_SLICE, UItems.JUICE).forceAddTag(ConventionalItemTags.WATER_BUCKETS);
        valueLookupBuilder(UTags.Items.FALLS_SLOWLY).add(Items.FEATHER, UItems.CLOUD_LUMP).forceAddTag(UTags.Items.MAGIC_FEATHERS);
        valueLookupBuilder(UTags.Items.IS_DELIVERED_AGGRESSIVELY).forceAddTag(ItemTags.ANVIL);
        valueLookupBuilder(UTags.Items.SPOOKED_MOB_DROPS).add(Items.BRICK);
        valueLookupBuilder(UTags.Items.TINTED_SHADES).add(
                UItems.SUNGLASSES
        );
        valueLookupBuilder(UTags.Items.PROTECTS_BAT_PONY_EYES).add(
                Items.CARVED_PUMPKIN, Items.SKELETON_SKULL, Items.WITHER_SKELETON_SKULL, Items.PLAYER_HEAD,
                Items.ZOMBIE_HEAD, Items.CREEPER_HEAD, Items.DRAGON_HEAD, Items.PIGLIN_HEAD,
                UItems.SUNGLASSES
        );
        valueLookupBuilder(UTags.Items.FLOATS_ON_CLOUDS)
            .forceAddTag(UTags.Items.CLOUD_BEDS)
            .forceAddTag(UTags.Items.CLOUD_SLABS)
            .forceAddTag(UTags.Items.CLOUD_STAIRS)
            .forceAddTag(UTags.Items.CLOUD_BLOCKS)
            .add(UItems.CLOUD_LUMP);
        valueLookupBuilder(UTags.Items.CONTAINER_WITH_LOVE).add(UItems.LOVE_BOTTLE, UItems.LOVE_BUCKET, UItems.LOVE_MUG);
        valueLookupBuilder(UTags.Items.HAS_NO_TRAITS).add(
                Items.AIR, Items.SPAWNER, Items.STRUCTURE_VOID, Items.STRUCTURE_BLOCK,
                Items.COMMAND_BLOCK, Items.CHAIN_COMMAND_BLOCK, Items.REPEATING_COMMAND_BLOCK,
                Items.LIGHT, Items.JIGSAW, Items.BARRIER, Items.BEDROCK, Items.END_PORTAL_FRAME,
                Items.DEBUG_STICK, Items.COMMAND_BLOCK_MINECART,
                UItems.PLUNDER_VINE
        ).forceAddTag(UTags.Items.BADGES);
        valueLookupBuilder(UTags.Items.LOOT_BUG_COMMON_DROPS).forceAddTag(ConventionalItemTags.NUGGETS);
        valueLookupBuilder(UTags.Items.LOOT_BUG_RARE_DROPS).add(
                    Items.DIAMOND, Items.GOLDEN_APPLE, Items.GOLDEN_CARROT,
                    Items.GOLDEN_HELMET, Items.GOLDEN_BOOTS, Items.GOLDEN_LEGGINGS, Items.GOLDEN_CHESTPLATE,
                    Items.GOLDEN_HORSE_ARMOR,
                    Items.GOLDEN_PICKAXE, Items.GOLDEN_SHOVEL, Items.GOLDEN_AXE, Items.GOLDEN_SWORD, Items.GOLDEN_HOE,
                    UItems.GOLDEN_HORSE_SHOE, UItems.GOLDEN_POLEARM, UItems.GOLDEN_FEATHER, UItems.GOLDEN_WING,
                    UItems.GOLDEN_OAK_SEEDS
            ).forceAddTag(ConventionalItemTags.GOLD_INGOTS).forceAddTag(ConventionalItemTags.GOLD_RAW_MATERIALS).forceAddTag(ConventionalItemTags.STORAGE_BLOCKS_RAW_GOLD)
            .addOptionalTag(FarmersDelightContent.GOLDEN_KNIFE);
        valueLookupBuilder(UTags.Items.LOOT_BUG_EPIC_DROPS).add(
                Items.DIAMOND_BLOCK,
                Items.DIAMOND_HELMET, Items.DIAMOND_BOOTS, Items.DIAMOND_LEGGINGS, Items.DIAMOND_CHESTPLATE,
                Items.DIAMOND_HORSE_ARMOR,
                Items.DIAMOND_PICKAXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_AXE, Items.DIAMOND_SWORD, Items.DIAMOND_HOE,
                UItems.DIAMOND_POLEARM
        ).forceAddTag(UTags.Items.BADGES).forceAddTag(ConventionalItemTags.GOLD_INGOTS);
        valueLookupBuilder(UTags.Items.SHELLS).add(Items.NAUTILUS_SHELL, UItems.CLAM_SHELL, UItems.SCALLOP_SHELL, UItems.TURRET_SHELL);
        valueLookupBuilder(UTags.Items.SPECIAL_SHELLS).add(UItems.SHELLY);
        valueLookupBuilder(UTags.Items.ROCK_STEWS).add(UItems.ROCK_STEW);
        valueLookupBuilder(UTags.Items.HIGH_QUALITY_SEA_VEGETABLES)
            .add(Items.DRIED_KELP_BLOCK, Items.GLOW_LICHEN)
            .forceAddTag(UConventionalTags.Items.CORAL_BLOCKS);
        valueLookupBuilder(UTags.Items.LOW_QUALITY_SEA_VEGETABLES)
            .add(Items.KELP, Items.DRIED_KELP, Items.SEAGRASS, Items.SEA_PICKLE)
            .forceAddTag(UConventionalTags.Items.CORALS).forceAddTag(UConventionalTags.Items.CORAL_FANS);

        valueLookupBuilder(ItemTags.MELEE_WEAPON_ENCHANTABLE).forceAddTag(UTags.Items.POLEARMS);
        valueLookupBuilder(ItemTags.SHARP_WEAPON_ENCHANTABLE).addTag(UTags.Items.POLEARMS);
        valueLookupBuilder(ItemTags.DURABILITY_ENCHANTABLE).addTag(UTags.Items.HORSE_SHOES);

        exportForagingTags();
        exportCreativeTabs();
        exportFarmersDelightItems();
    }

    private void copyBlockTags() {
        copy(BlockTags.LEAVES, ItemTags.LEAVES);
        copy(BlockTags.LOGS_THAT_BURN, ItemTags.LOGS_THAT_BURN);
        copy(BlockTags.LOGS, ItemTags.LOGS);
        copy(BlockTags.PLANKS, ItemTags.PLANKS);
        copy(BlockTags.WOODEN_BUTTONS, ItemTags.WOODEN_BUTTONS);
        copy(BlockTags.WOODEN_DOORS, ItemTags.WOODEN_DOORS);
        copy(BlockTags.FENCE_GATES, ItemTags.FENCE_GATES);
        copy(BlockTags.WOODEN_FENCES, ItemTags.WOODEN_FENCES);
        copy(BlockTags.WOODEN_PRESSURE_PLATES, ItemTags.WOODEN_PRESSURE_PLATES);
        copy(BlockTags.SLABS, ItemTags.SLABS);
        copy(BlockTags.WOODEN_SLABS, ItemTags.WOODEN_SLABS);
        copy(BlockTags.STAIRS, ItemTags.STAIRS);
        copy(BlockTags.WOODEN_STAIRS, ItemTags.WOODEN_STAIRS);
        copy(BlockTags.TRAPDOORS, ItemTags.TRAPDOORS);
        copy(BlockTags.WOODEN_TRAPDOORS, ItemTags.WOODEN_TRAPDOORS);
        copy(BlockTags.SAPLINGS, ItemTags.SAPLINGS);

        copy(UTags.Blocks.ZAP_LOGS, UTags.Items.ZAP_LOGS);
        copy(UTags.Blocks.WAXED_ZAP_LOGS, UTags.Items.WAXED_ZAP_LOGS);
        copy(UTags.Blocks.PALM_LOGS, UTags.Items.PALM_LOGS);
        copy(UTags.Blocks.GOLDEN_OAK_LOGS, UTags.Items.GOLDEN_OAK_LOGS);
        copy(UTags.Blocks.CLOUD_BEDS, UTags.Items.CLOUD_BEDS);
        copy(UTags.Blocks.CLOUD_SLABS, UTags.Items.CLOUD_SLABS);
        copy(UTags.Blocks.CLOUD_STAIRS, UTags.Items.CLOUD_STAIRS);
        copy(UTags.Blocks.CLOUD_BLOCKS, UTags.Items.CLOUD_BLOCKS);
        copy(UTags.Blocks.CHITIN_BLOCKS, UTags.Items.CHITIN_BLOCKS);

        copy(SereneSeasonsTags.Blocks.AUTUMN_CROPS, SereneSeasonsTags.Items.AUTUMN_CROPS);
        copy(SereneSeasonsTags.Blocks.WINTER_CROPS, SereneSeasonsTags.Items.WINTER_CROPS);
        copy(SereneSeasonsTags.Blocks.SPRING_CROPS, SereneSeasonsTags.Items.SPRING_CROPS);
        copy(SereneSeasonsTags.Blocks.SUMMER_CROPS, SereneSeasonsTags.Items.SUMMER_CROPS);
    }

    private void exportForagingTags() {
        valueLookupBuilder(UTags.Items.FORAGE_BLINDING).add(Items.OXEYE_DAISY);
        valueLookupBuilder(UTags.Items.FORAGE_DANGEROUS).add(Items.POPPY, Items.LILY_OF_THE_VALLEY);
        valueLookupBuilder(UTags.Items.FORAGE_FILLING).add(Items.HAY_BLOCK);
        valueLookupBuilder(UTags.Items.FORAGE_SAFE).add(Items.BLUE_ORCHID, Items.RED_TULIP, Items.ORANGE_TULIP,
                Items.PINK_TULIP, Items.CORNFLOWER, Items.PEONY, Items.SUNFLOWER, Items.DANDELION, Items.LILAC, Items.TALL_GRASS,
                Items.DEAD_BUSH, Items.PINK_PETALS
        ).forceAddTag(UConventionalTags.Items.MUSHROOMS).forceAddTag(ItemTags.SAPLINGS);
        valueLookupBuilder(UTags.Items.FORAGE_NAUSEATING).add(Items.SHORT_GRASS, UItems.CIDER);
        valueLookupBuilder(UTags.Items.FORAGE_PRICKLY).add(Items.ROSE_BUSH).forceAddTag(ItemTags.SAPLINGS);
        valueLookupBuilder(UTags.Items.FORAGE_GLOWING).add(Items.AZURE_BLUET, Items.TORCHFLOWER);
        valueLookupBuilder(UTags.Items.FORAGE_RISKY).add(Items.ALLIUM, Items.WHITE_TULIP, UItems.BURNED_JUICE);
        valueLookupBuilder(UTags.Items.FORAGE_STRENGHENING).add(Items.FERN);
        valueLookupBuilder(UTags.Items.FORAGE_SEVERE_NAUSEATING).add(Items.PITCHER_PLANT);
        valueLookupBuilder(UTags.Items.FORAGE_SEVERE_PRICKLY).add(Items.LARGE_FERN);
        valueLookupBuilder(UTags.Items.GROUP_FORAGING)
            .forceAddTag(UTags.Items.FORAGE_BLINDING)
            .forceAddTag(UTags.Items.FORAGE_DANGEROUS)
            .forceAddTag(UTags.Items.FORAGE_FILLING)
            .forceAddTag(UTags.Items.FORAGE_SAFE)
            .forceAddTag(UTags.Items.FORAGE_NAUSEATING)
            .forceAddTag(UTags.Items.FORAGE_PRICKLY)
            .forceAddTag(UTags.Items.FORAGE_GLOWING)
            .forceAddTag(UTags.Items.FORAGE_RISKY)
            .forceAddTag(UTags.Items.FORAGE_STRENGHENING)
            .forceAddTag(UTags.Items.FORAGE_SEVERE_NAUSEATING)
            .forceAddTag(UTags.Items.FORAGE_SEVERE_PRICKLY);
    }

    private void exportCreativeTabs() {
        valueLookupBuilder(UTags.Items.GROUP_UNICORN).add(
                UItems.SPELLBOOK, UItems.GEMSTONE, UItems.BOTCHED_GEM, UItems.FRIENDSHIP_BRACELET,
                UItems.CRYSTAL_HEART, UItems.CRYSTAL_SHARD, UBlocks.CRYSTAL_DOOR.asItem(),
                UItems.MEADOWBROOKS_STAFF, UItems.MAGIC_STAFF, UItems.GROGARS_BELL,
                UItems.DRAGON_BREATH_SCROLL, UItems.PEGASUS_AMULET, UItems.ALICORN_AMULET,
                UItems.BROKEN_ALICORN_AMULET, UItems.UNICORN_AMULET, UItems.SPECTRAL_CLOCK
        );
        valueLookupBuilder(UTags.Items.GROUP_PEGASUS)
            .add(UBlocks.SHAPING_BENCH.asItem(), UBlocks.CLOUD_CHEST.asItem(), UItems.CLOUD_LUMP)
            .add(List.of(UBlockFamilies.CLOUD, UBlockFamilies.CLOUD_PLANKS, UBlockFamilies.CLOUD_BRICKS, UBlockFamilies.DENSE_CLOUD, UBlockFamilies.ETCHED_CLOUD)
                    .stream()
                    .map(BlockFamily::getVariants)
                    .map(Map::values)
                    .flatMap(Collection::stream)
                    .map(ItemConvertible::asItem)
                    .filter(Objects::nonNull)
                    .toArray(Item[]::new))
            .add(UBlocks.UNSTABLE_CLOUD.asItem(), UBlocks.CLOUD_PILLAR.asItem(), UBlocks.CLOUD_DOOR.asItem(), UBlocks.CLOUD_BED.asItem())
            .forceAddTag(UTags.Items.BED_SHEETS)
            .forceAddTag(ConventionalItemTags.RAW_FISH_FOODS)
            .forceAddTag(ConventionalItemTags.COOKED_FISH_FOODS)
            .forceAddTag(UConventionalTags.Items.ROTTEN_FISH)
            .forceAddTag(UTags.Items.CLOUD_JARS)
            .add(UItems.LIGHTNING_JAR)
            .forceAddTag(UTags.Items.POLEARMS)
            .add(UItems.PEGASUS_FEATHER, UItems.GRYPHON_FEATHER, UItems.GOLDEN_FEATHER, UItems.GOLDEN_WING);
        valueLookupBuilder(UTags.Items.GROUP_EARTH_PONY)
            .add(
                UBlocks.GREEN_APPLE_LEAVES.asItem(), UBlocks.SWEET_APPLE_LEAVES.asItem(), UBlocks.SOUR_APPLE_LEAVES.asItem(), UBlocks.ZAP_LEAVES.asItem(), UBlocks.FLOWERING_ZAP_LEAVES.asItem(),
                UBlocks.ZAP_LOG.asItem(), UBlocks.ZAP_WOOD.asItem(),
                UBlocks.STRIPPED_ZAP_LOG.asItem(), UBlocks.STRIPPED_ZAP_WOOD.asItem(),
                UBlocks.ZAP_PLANKS.asItem(), UBlocks.ZAP_STAIRS.asItem(), UBlocks.ZAP_SLAB.asItem(), UBlocks.ZAP_FENCE.asItem(), UBlocks.ZAP_FENCE_GATE.asItem(),

                UBlocks.WAXED_ZAP_LOG.asItem(), UBlocks.WAXED_ZAP_WOOD.asItem(),
                UBlocks.WAXED_STRIPPED_ZAP_LOG.asItem(), UBlocks.WAXED_STRIPPED_ZAP_WOOD.asItem(),
                UBlocks.WAXED_ZAP_PLANKS.asItem(), UBlocks.WAXED_ZAP_STAIRS.asItem(), UBlocks.WAXED_ZAP_SLAB.asItem(), UBlocks.WAXED_ZAP_FENCE.asItem(), UBlocks.WAXED_ZAP_FENCE_GATE.asItem(),

                UItems.CANDIED_APPLE, UBlocks.STABLE_DOOR.asItem(), UBlocks.DARK_OAK_DOOR.asItem())
            .forceAddTag(UTags.Items.FRESH_APPLES)
            .add(
                UItems.ZAP_APPLE, UItems.ZAP_BULB, UItems.ROTTEN_APPLE,
                UItems.GREEN_APPLE_SEEDS, UItems.SWEET_APPLE_SEEDS, UItems.SOUR_APPLE_SEEDS,
                UTreeGen.ZAP_APPLE_TREE.sapling().get().asItem(),
                UTreeGen.BANANA_TREE.sapling().get().asItem(),
                UItems.CURING_JOKE, UItems.MANGO, UItems.EMPTY_JAR, UItems.COOKED_ZAP_APPLE,
                UItems.ZAP_APPLE_JAM_JAR,
                UItems.OAT_SEEDS, UItems.OATS, UItems.IMPORTED_OATS,
                UItems.OATMEAL, UItems.OATMEAL_COOKIE, UItems.CHOCOLATE_OATMEAL_COOKIE,
                UItems.DAFFODIL_DAISY_SANDWICH, UItems.HAY_BURGER, UItems.HAY_BURGER, UItems.HAY_FRIES,
                UItems.CRISPY_HAY_FRIES, UItems.HORSE_SHOE_FRIES, UItems.WHEAT_WORMS,
                UItems.BAITED_FISHING_ROD, UBlocks.WORM_BLOCK.asItem(),
                UItems.MUFFIN, UItems.SCONE, UItems.ACORN, UItems.PINECONE, UItems.PINECONE_COOKIE,
                UItems.BOWL_OF_NUTS, UItems.CRYSTAL_SHARD, UItems.PEBBLES, UItems.ROCK, UItems.WEIRD_ROCK,
                UItems.ROCK_STEW, UItems.ROCK_CANDY, UItems.SALT_CUBE, UItems.MUG, UItems.CIDER, UItems.JUICE,
                UItems.BURNED_JUICE, UItems.TOAST, UItems.JAM_TOAST, UItems.BURNED_TOAST, UItems.APPLE_PIE,
                UItems.APPLE_PIE_HOOF, UItems.APPLE_PIE_SLICE, UBlocks.WEATHER_VANE.asItem()
            )
            .forceAddTag(UTags.Items.BASKETS)
            .add(UItems.GIANT_BALLOON, UBlocks.CLOTH_BED.asItem())
            .forceAddTag(UTags.Items.BED_SHEETS);
        valueLookupBuilder(UTags.Items.GROUP_BAT_PONY)
            .forceAddTag(UConventionalTags.Items.RAW_INSECT)
            .forceAddTag(UConventionalTags.Items.COOKED_INSECT)
            .forceAddTag(UTags.Items.POLEARMS)
            .add(
                UBlocks.MANGO_LEAVES.asItem(), UTreeGen.MANGO_TREE.sapling().get().asItem(), UItems.MANGO,
                UItems.PINEAPPLE, UItems.PINEAPPLE_CROWN, UItems.BANANA, UItems.SUNGLASSES, UItems.BROKEN_SUNGLASSES
            );
        valueLookupBuilder(UTags.Items.GROUP_CHANGELING)
            .add(
                UItems.CARAPACE, UBlocks.SURFACE_CHITIN.asItem(), UBlocks.CHITIN.asItem(),
                UBlockFamilies.CHISELED_CHITIN.getBaseBlock().asItem(),
                UBlockFamilies.POLISHED_CHITIN.getBaseBlock().asItem()
            )
            .add(UBlockFamilies.CHISELED_CHITIN.getVariants().values().stream().map(ItemConvertible::asItem).toArray(Item[]::new))
            .add(UBlockFamilies.POLISHED_CHITIN.getVariants().values().stream().map(ItemConvertible::asItem).toArray(Item[]::new))
            .add(
                UBlocks.CHISELLED_CHITIN_HULL.asItem(),
                UBlocks.POLISHED_CHITIN_HULL.asItem(),
                UBlocks.CHITIN_SPIKES.asItem(),
                UBlocks.SLIME_PUSTULE.asItem(),
                UBlocks.MYSTERIOUS_EGG.asItem(), UItems.GREEN_FRIED_EGG,
                UBlocks.HIVE.asItem(),
                UBlocks.SLIME.asItem()
            )
            .forceAddTag(ConventionalItemTags.RAW_MEAT_FOODS)
            .forceAddTag(ConventionalItemTags.COOKED_MEAT_FOODS)
            .forceAddTag(UConventionalTags.Items.ROTTEN_MEAT)
            .forceAddTag(UConventionalTags.Items.RAW_INSECT)
            .forceAddTag(UConventionalTags.Items.COOKED_INSECT)
            .forceAddTag(UConventionalTags.Items.ROTTEN_INSECT)
            .forceAddTag(UTags.Items.CONTAINER_WITH_LOVE);
        valueLookupBuilder(UTags.Items.GROUP_SEA_PONY)
            .add(UItems.PEARL_NECKLACE)
            .forceAddTag(UTags.Items.SHELLS)
            .forceAddTag(UTags.Items.SPECIAL_SHELLS)
            .forceAddTag(UTags.Items.LOW_QUALITY_SEA_VEGETABLES)
            .forceAddTag(UTags.Items.HIGH_QUALITY_SEA_VEGETABLES);
    }

    private void exportConventionalTags() {
        copy(ConventionalBlockTags.CONCRETES, UConventionalTags.Items.CONCRETES);
        copy(UConventionalTags.Blocks.CORAL_BLOCKS, UConventionalTags.Items.CORAL_BLOCKS);
        copy(UConventionalTags.Blocks.CORAL_FANS, UConventionalTags.Items.CORAL_FANS);
        copy(UConventionalTags.Blocks.CORALS, UConventionalTags.Items.CORALS);
        valueLookupBuilder(UConventionalTags.Items.ACORNS).add(UItems.ACORN);
        valueLookupBuilder(UConventionalTags.Items.APPLES)
            .add(Items.APPLE, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, UItems.ROTTEN_APPLE)
            .forceAddTag(UTags.Items.FRESH_APPLES)
            .addOptionalTag(cTag("pyrite_apples")) // no idea which mod add pyrite apples
        ;
        valueLookupBuilder(ConventionalItemTags.WOODEN_RODS).add(UItems.GOLDEN_STICK);
        valueLookupBuilder(UConventionalTags.Items.BANANAS).add(UItems.BANANA);
        valueLookupBuilder(ConventionalItemTags.RAW_FISH_FOODS).addOptionalTag(cTag("mollusks"));
        valueLookupBuilder(ConventionalItemTags.COOKED_FISH_FOODS).add(UItems.COOKED_TROPICAL_FISH, UItems.COOKED_PUFFERFISH, UItems.FRIED_AXOLOTL);
        valueLookupBuilder(UConventionalTags.Items.ROTTEN_FISH).add(UItems.ROTTEN_COD, UItems.ROTTEN_TROPICAL_FISH, UItems.ROTTEN_SALMON, UItems.ROTTEN_PUFFERFISH);
        valueLookupBuilder(ItemTags.FISHES).add(
                UItems.COOKED_TROPICAL_FISH, UItems.COOKED_PUFFERFISH, UItems.FRIED_AXOLOTL,
                UItems.ROTTEN_COD, UItems.ROTTEN_TROPICAL_FISH, UItems.ROTTEN_SALMON, UItems.ROTTEN_PUFFERFISH
        );
        builder(ConventionalItemTags.COOKED_MEAT_FOODS)
            .addOptionalTag(cTag("cooked_bacon"))
            .addOptionalTag(cTag("cooked_beef"))
            .addOptionalTag(cTag("cooked_chicken"))
            .addOptionalTag(cTag("cooked_mutton"))
            .addOptionalTag(cTag("cooked_pork"))
            .addOptionalTag(cTag("fried_chickens"))
            .addOptionalTag(cTag("hamburgers"))
            .addOptionalTag(cTag("pork_and_beans"))
            .addOptionalTag(cTag("pork_jerkies"))
            .addOptionalTag(cTag("protien"));
        builder(ConventionalItemTags.RAW_MEAT_FOODS)
            .addOptionalTag(cTag("raw_bacon"))
            .addOptionalTag(cTag("raw_beef"))
            .addOptionalTag(cTag("raw_chicken"))
            .addOptionalTag(cTag("raw_mutton"))
            .addOptionalTag(cTag("raw_pork"))
            .addOptionalTag(cTag("lemon_chickens"));
        valueLookupBuilder(UConventionalTags.Items.ROTTEN_MEAT).add(Items.ROTTEN_FLESH);
        valueLookupBuilder(UConventionalTags.Items.ROTTEN_INSECT).add(Items.FERMENTED_SPIDER_EYE);
        valueLookupBuilder(UConventionalTags.Items.COOKED_INSECT).add(UItems.COOKED_FROG_LEGS);
        valueLookupBuilder(UConventionalTags.Items.RAW_INSECT).add(Items.SPIDER_EYE, UItems.BUTTERFLY, UItems.FROG_LEGS, UItems.WHEAT_WORMS, UBlocks.WORM_BLOCK.asItem());
        valueLookupBuilder(UConventionalTags.Items.WORMS).add(UItems.WHEAT_WORMS);
        valueLookupBuilder(UConventionalTags.Items.ROCKS).add(UItems.ROCK);
        valueLookupBuilder(UConventionalTags.Items.GEMS).add(UItems.GEMSTONE, UItems.BOTCHED_GEM);
        valueLookupBuilder(UConventionalTags.Items.PINECONES).add(UItems.PINECONE);
        valueLookupBuilder(UConventionalTags.Items.PINEAPPLES).add(UItems.PINEAPPLE);
        valueLookupBuilder(UConventionalTags.Items.MANGOES).add(UItems.MANGO);
        valueLookupBuilder(UConventionalTags.Items.MUSHROOMS).add(Items.RED_MUSHROOM, Items.BROWN_MUSHROOM);
        valueLookupBuilder(UConventionalTags.Items.MUFFINS).add(UItems.MUFFIN);
        valueLookupBuilder(UConventionalTags.Items.SEEDS).add(Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.TORCHFLOWER_SEEDS, Items.WHEAT_SEEDS)
            .add(UItems.OAT_SEEDS)
            .forceAddTag(UTags.Items.APPLE_SEEDS);
        valueLookupBuilder(UConventionalTags.Items.COOKIES).add(Items.COOKIE, UItems.OATMEAL_COOKIE, UItems.CHOCOLATE_OATMEAL_COOKIE, UItems.PINECONE_COOKIE);
        valueLookupBuilder(UConventionalTags.Items.OATMEALS).add(UItems.OATMEAL);
        valueLookupBuilder(UConventionalTags.Items.GRAIN).add(Items.WHEAT, UItems.OATS);
        valueLookupBuilder(UConventionalTags.Items.NUTS).add(UItems.BOWL_OF_NUTS)
            .addOptionalTag(UConventionalTags.Items.CROPS_PEANUTS)
            .forceAddTag(UConventionalTags.Items.ACORNS);
        builder(UConventionalTags.Items.NUTS)
            .addOptional(RegistryKey.of(RegistryKeys.ITEM, Identifier.of("garnished", "nuts")))
            .addOptional(RegistryKey.of(RegistryKeys.ITEM, Identifier.of("garnished", "nut_mix")))
            .addOptional(RegistryKey.of(RegistryKeys.ITEM, Identifier.of("garnished", "neverable_delecacies")));
        valueLookupBuilder(ConventionalItemTags.FRUIT_FOODS)
            .add(Items.MELON_SLICE, Items.SWEET_BERRIES, Items.GLOW_BERRIES, Items.CHORUS_FRUIT)
            .add(UItems.JUICE, UItems.ZAP_APPLE, UItems.ZAP_BULB)
            .forceAddTag(UConventionalTags.Items.MANGOES)
            .forceAddTag(UConventionalTags.Items.PINEAPPLES)
            .forceAddTag(UConventionalTags.Items.APPLES)
            .forceAddTag(UConventionalTags.Items.BANANAS)
            .addOptionalTag(TagKey.of(RegistryKeys.ITEM, Identifier.of("garnished", "berries")));
        valueLookupBuilder(UConventionalTags.Items.DESSERTS).add(Items.CAKE, UItems.APPLE_PIE_SLICE).forceAddTag(UTags.Items.PIES);
        valueLookupBuilder(ConventionalItemTags.CANDY_FOODS).add(Items.SUGAR, UItems.ROCK_CANDY, UItems.CANDIED_APPLE);
        valueLookupBuilder(UTags.Items.BAKED_GOODS).add(
                Items.BREAD, Items.COOKIE, Items.PUMPKIN_PIE,
                UItems.MUFFIN, UItems.SCONE, UItems.COOKED_ZAP_APPLE, UItems.TOAST, UItems.BURNED_TOAST, UItems.JAM_TOAST, UItems.IMPORTED_OATS,
                UItems.HAY_FRIES, UItems.CRISPY_HAY_FRIES, UItems.HORSE_SHOE_FRIES)
            .forceAddTag(UConventionalTags.Items.OATMEALS)
            .forceAddTag(UConventionalTags.Items.COOKIES);
    }

    private void exportFarmersDelightItems() {
        builder(UTags.Items.COOLS_OFF_KIRINS)
            .addOptional(FarmersDelightContent.item("melon_popsicle"))
            .addOptional(FarmersDelightContent.item("melon_juice"));
        valueLookupBuilder(FarmersDelightContent.CABBAGE_ROLE_INGREDIENTS).add(UItems.OATS, UItems.ROCK, UItems.WHEAT_WORMS);
        valueLookupBuilder(FarmersDelightContent.COMFORT_FOODS).add(UItems.OATMEAL, UItems.ROCK_STEW, UItems.MUFFIN);
        builder(ConventionalItemTags.RAW_FISH_FOODS)
            .addOptional(FarmersDelightContent.item("cod_roll"))
            .addOptional(FarmersDelightContent.item("salmon_roll"))
            .addOptional(FarmersDelightContent.item("cod_slice"))
            .addOptional(FarmersDelightContent.item("salmon_slice"));
        builder(ConventionalItemTags.COOKED_FISH_FOODS)
            .addOptional(FarmersDelightContent.item("fish_stew"))
            .addOptional(FarmersDelightContent.item("baked_cod_stew"))
            .addOptional(FarmersDelightContent.item("grilled_salmon"));
        builder(ConventionalItemTags.RAW_MEAT_FOODS)
            .addOptional(FarmersDelightContent.item("ham"));
        builder(ConventionalItemTags.COOKED_MEAT_FOODS)
            .addOptional(FarmersDelightContent.item("chicken_soup"))
            .addOptional(FarmersDelightContent.item("bacon_and_eggs"))
            .addOptional(FarmersDelightContent.item("pasta_with_meatballs"))
            .addOptional(FarmersDelightContent.item("beef_stew"))
            .addOptional(FarmersDelightContent.item("bone_broth"))
            .addOptional(FarmersDelightContent.item("mutton_wrap"))
            .addOptional(FarmersDelightContent.item("bacon_sandwich"))
            .addOptional(FarmersDelightContent.item("hamburger"))
            .addOptional(FarmersDelightContent.item("chicken_sandwich"))
            .addOptional(FarmersDelightContent.item("barbecue_stick"))
            .addOptional(FarmersDelightContent.item("smoked_ham"))
            .addOptional(FarmersDelightContent.item("honey_glazed_ham"))
            .addOptional(FarmersDelightContent.item("honey_glazed_ham_block"))
            .addOptional(FarmersDelightContent.item("roast_chicken"))
            .addOptional(FarmersDelightContent.item("roast_chicken_block"))
            .addOptional(FarmersDelightContent.item("steak_and_potatoes"))
            .addOptional(FarmersDelightContent.item("roasted_mutton_chops"))
            .addOptional(FarmersDelightContent.item("pasta_with_mutton_chop"));
        builder(ConventionalItemTags.FRUIT_FOODS)
            .addOptional(FarmersDelightContent.item("pumpkin_slice"))
            .addOptional(FarmersDelightContent.item("tomato"))
            .addOptional(FarmersDelightContent.item("melon_juice"))
            .addOptional(FarmersDelightContent.item("fruit_salad"));
        builder(UConventionalTags.Items.DESSERTS)
            .addOptional(FarmersDelightContent.item("sweet_berry_cheesecake"))
            .addOptional(FarmersDelightContent.item("sweet_berry_cheesecake_slice"))
            .addOptional(FarmersDelightContent.item("chocolate_pie_slice"))
            .addOptional(FarmersDelightContent.item("cake_slice"))
            .addOptional(FarmersDelightContent.item("apple_pie_slice"))
            .addOptional(FarmersDelightContent.item("glow_berry_custard"));
        builder(UConventionalTags.Items.COOKIES)
            .addOptional(FarmersDelightContent.item("sweet_berry_cookie"))
            .addOptional(FarmersDelightContent.item("honey_cookie"));
        builder(UTags.Items.BAKED_GOODS)
            .addOptional(FarmersDelightContent.item("wheat_dough"))
            .addOptional(FarmersDelightContent.item("raw_pasta"))
            .addOptional(FarmersDelightContent.item("pie_crust"))
            .addOptional(FarmersDelightContent.item("egg_sandwich"));
        builder(UTags.Items.HIGH_QUALITY_SEA_VEGETABLES)
            .addOptional(FarmersDelightContent.item("kelp_roll"));
        builder(UTags.Items.LOW_QUALITY_SEA_VEGETABLES)
            .addOptional(FarmersDelightContent.item("kelp_roll_slice"));
        builder(UTags.Items.FORAGE_FILLING)
            .addOptional(FarmersDelightContent.item("horse_feed"))
            .addOptional(FarmersDelightContent.item("rice_bale"))
            .addOptional(FarmersDelightContent.item("straw_bale"));
        builder(UTags.Items.FORAGE_SAFE)
            .addOptional(FarmersDelightContent.item("sandy_shrub"))
            .addOptional(FarmersDelightContent.item("wild_cabbages"))
            .addOptional(FarmersDelightContent.item("wild_onions"))
            .addOptional(FarmersDelightContent.item("wild_carrots"))
            .addOptional(FarmersDelightContent.item("wild_beetroots"))
            .addOptional(FarmersDelightContent.item("wild_rice"));
        builder(UTags.Items.FORAGE_RISKY)
            .addOptional(FarmersDelightContent.item("wild_tomatoes"))
            .addOptional(FarmersDelightContent.item("wild_potatoes"))
            .addOptionalTag(UConventionalTags.Items.MEADS);
    }

    static TagKey<Item> cTag(String name) {
        return TagKey.of(RegistryKeys.ITEM, Identifier.of("c", name));
    }
}
