package dev.industrialthreshold.core;

import dev.industrialthreshold.gametest.SqTests;
import dev.industrialthreshold.machine.LaboratoryBlock;
import dev.industrialthreshold.machine.LaboratoryEntity;
import dev.industrialthreshold.machine.SuppressorBlock;
import dev.industrialthreshold.machine.SuppressorEntity;
import dev.industrialthreshold.machine.AnchorBlock;
import dev.industrialthreshold.machine.EnergyPortBlock;
import dev.industrialthreshold.machine.EnergyPortEntity;
import dev.industrialthreshold.machine.GatewayBlock;
import dev.industrialthreshold.machine.GatewayEntity;
import dev.industrialthreshold.machine.AnchorEntity;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import dev.industrialthreshold.machine.AnchorMenu;
import dev.industrialthreshold.machine.BenchBlock;
import dev.industrialthreshold.machine.ThresholdBlock;
import dev.industrialthreshold.machine.ThresholdEntity;
import dev.industrialthreshold.machine.BenchEntity;
import dev.industrialthreshold.machine.SurveyDrill;
import dev.industrialthreshold.machine.OriginConsole;
import dev.industrialthreshold.machine.SurveyRelay;
import dev.industrialthreshold.entity.SurveyContact;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(IndustrialThreshold.ID)
public final class IndustrialThreshold {
    public static final String ID = "industrial_threshold";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final DeferredBlock<net.minecraft.world.level.block.Block> WALLPAPER = BLOCKS.register("office_wallpaper", () -> new dev.industrialthreshold.worldgen.OfficeFixture(net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.YELLOW_TERRACOTTA).dynamicShape()));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> CARPET = BLOCKS.registerSimpleBlock("office_carpet", net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.BROWN_WOOL));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> TILE = BLOCKS.registerSimpleBlock("office_ceiling", net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.SMOOTH_SANDSTONE));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> TUBE = BLOCKS.registerSimpleBlock("office_tube", net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.SEA_LANTERN));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> CABINET = BLOCKS.register("service_cabinet", () -> new dev.industrialthreshold.worldgen.OfficeFixture(net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK).dynamicShape()));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> PIPE =
            BLOCKS.register("thermal_pipe", dev.industrialthreshold.worldgen.ThermalPipeBlock::new);
    public static final DeferredBlock<BenchBlock> SOURCE = BLOCKS.register("debug_source", BenchBlock::new);
    public static final DeferredBlock<BenchBlock> SINK = BLOCKS.register("debug_sink", BenchBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BenchEntity>> BENCH =
            ENTITIES.register("debug_port", () -> BlockEntityType.Builder.of(BenchEntity::new, SOURCE.get(), SINK.get()).build(null));

    public static final DeferredBlock<net.minecraft.world.level.block.Block> STRAINER = BLOCKS.registerSimpleBlock("sample_strainer",
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(3).noOcclusion());
    public static final DeferredBlock<net.minecraft.world.level.block.Block> BUS = BLOCKS.registerSimpleBlock("power_plinth",
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(4).noOcclusion());
    public static final DeferredBlock<net.minecraft.world.level.block.Block> COIL = BLOCKS.registerSimpleBlock("induction_winding",
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(4).noOcclusion());
    public static final DeferredBlock<net.minecraft.world.level.block.Block> CROWN = BLOCKS.registerSimpleBlock("discharge_head",
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(4).noOcclusion());
    public static final DeferredBlock<OriginConsole> CONSOLE = BLOCKS.register("origin_console", OriginConsole::new);
    public static final DeferredBlock<SurveyRelay> RELAY =
            BLOCKS.register("survey_relay", SurveyRelay::new);
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<SurveyRelay.Node>> NODE =
            ENTITIES.register("survey_relay", () -> BlockEntityType.Builder.of(SurveyRelay.Node::new, RELAY.get()).build(null));
    public static final DeferredBlock<SurveyDrill> DRILL =
            BLOCKS.register("survey_drill", SurveyDrill::new);
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<SurveyDrill.Drive>> DRIVE =
            ENTITIES.register("survey_drill", () -> BlockEntityType.Builder.of(SurveyDrill.Drive::new, DRILL.get()).build(null));

    public static final DeferredBlock<ThresholdBlock> THRESHOLD = BLOCKS.register("threshold_i", ThresholdBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThresholdEntity>> THRESHOLD_ENTITY =
            ENTITIES.register("threshold_i", () -> BlockEntityType.Builder.of(ThresholdEntity::new, THRESHOLD.get()).build(null));

    public static final DeferredBlock<dev.industrialthreshold.machine.SampleBenchBlock> SAMPLE_BENCH = BLOCKS.register("sample_bench", dev.industrialthreshold.machine.SampleBenchBlock::new);
    public static final DeferredBlock<LaboratoryBlock> LAB = BLOCKS.register("laboratory", LaboratoryBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaboratoryEntity>> LAB_ENTITY =
            ENTITIES.register("laboratory", () -> BlockEntityType.Builder.of(LaboratoryEntity::new, LAB.get()).build(null));

    public static final DeferredBlock<SuppressorBlock> SUPPRESSOR = BLOCKS.register("phase_suppressor", SuppressorBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SuppressorEntity>> SUPPRESSOR_ENTITY =
            ENTITIES.register("phase_suppressor", () -> BlockEntityType.Builder.of(SuppressorEntity::new, SUPPRESSOR.get()).build(null));

    public static final DeferredBlock<AnchorBlock> ANCHOR = BLOCKS.register("anchor_i", AnchorBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnchorEntity>> ANCHOR_ENTITY =
            ENTITIES.register("anchor_i", () -> BlockEntityType.Builder.of(AnchorEntity::new, ANCHOR.get()).build(null));

    public static final DeferredBlock<EnergyPortBlock> PORT = BLOCKS.register("energy_port", EnergyPortBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyPortEntity>> PORT_ENTITY =
            ENTITIES.register("energy_port", () -> BlockEntityType.Builder.of(EnergyPortEntity::new, PORT.get()).build(null));

    public static final DeferredBlock<GatewayBlock> GATEWAY = BLOCKS.register("gateway", GatewayBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GatewayEntity>> GATEWAY_ENTITY =
            ENTITIES.register("gateway", () -> BlockEntityType.Builder.of(GatewayEntity::new, GATEWAY.get()).build(null));

    public static final net.neoforged.neoforge.registries.DeferredItem<dev.industrialthreshold.expedition.ExpeditionJournal> JOURNAL =
            ITEMS.registerItem("expedition_journal", dev.industrialthreshold.expedition.ExpeditionJournal::new, new net.minecraft.world.item.Item.Properties().stacksTo(1));
    public static final net.neoforged.neoforge.registries.DeferredItem<dev.industrialthreshold.research.FieldScanner> SCANNER =
            ITEMS.registerItem("field_scanner", dev.industrialthreshold.research.FieldScanner::new, new net.minecraft.world.item.Item.Properties().stacksTo(1));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> SAMPLE =
            ITEMS.registerSimpleItem("anomaly_sample", new net.minecraft.world.item.Item.Properties().stacksTo(1));

    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> PHASE_CRYSTAL =
            ITEMS.registerItem("phase_crystal", dev.industrialthreshold.expedition.WarehouseDoor::new);

    private static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> MOBS = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<dev.industrialthreshold.entity.PhaseWatcher>> WATCHER =
            MOBS.register("phase_watcher", () -> net.minecraft.world.entity.EntityType.Builder.of(
                    dev.industrialthreshold.entity.PhaseWatcher::new, net.minecraft.world.entity.MobCategory.MONSTER)
                    .sized(.7f, 2.3f).clientTrackingRange(8).build(ID + ":phase_watcher"));

    public static final DeferredHolder<EntityType<?>,EntityType<SurveyContact>> ARCHITECT = registerContact("sector_architect");
    public static final DeferredHolder<EntityType<?>,EntityType<SurveyContact>> DUSK = registerContact("dusk_figure");

    private static DeferredHolder<EntityType<?>,EntityType<SurveyContact>> registerContact(String name) {
        return MOBS.register(name, () -> EntityType.Builder.of(SurveyContact::new, net.minecraft.world.entity.MobCategory.MONSTER)
                .sized(.6f,1.95f).build(ID+":"+name));
    }

    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, ID);
    public static final DeferredHolder<MenuType<?>, MenuType<AnchorMenu>> ANCHOR_MENU =
            MENUS.register("anchor_i", () -> new MenuType<>(AnchorMenu::new,
                    FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<dev.industrialthreshold.machine.PowerMenu>> POWER_MENU =
            MENUS.register("power_monitor", () -> new MenuType<>(dev.industrialthreshold.machine.PowerMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public IndustrialThreshold(IEventBus bus, net.neoforged.fml.ModContainer container) {
        dev.industrialthreshold.worldgen.StructureProtection.TYPES.register(bus);
        bus.addListener((net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent e) -> {
            e.register(dev.industrialthreshold.expedition.OriginOperation.TICKETS);
            e.register(dev.industrialthreshold.expedition.HomePowerChunks.TICKETS);
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.industrialthreshold.expedition.HomePowerChunks::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.industrialthreshold.expedition.OriginOperation::tick);
        bus.addListener(dev.industrialthreshold.research.ResearchRegistry::register);
        bus.addListener(dev.industrialthreshold.data.ExpeditionRecipes::gather);
        bus.addListener(dev.industrialthreshold.data.MachineLoot::gather);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.industrialthreshold.research.ResearchRegistry::validate);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, EnergyConfig.SPEC);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.industrialthreshold.expedition.ThresholdTravel::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.industrialthreshold.reality.StabilityService::afterTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.industrialthreshold.reality.StabilityService::onChunkUnload);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.industrialthreshold.expedition.ThresholdTravel::onPlayerClone);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.industrialthreshold.expedition.ExpeditionJournal::afterTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.industrialthreshold.machine.ThresholdFrame::leaveFrame);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.industrialthreshold.expedition.ExpeditionJournal::onLogin);
        var generators = DeferredRegister.create(Registries.CHUNK_GENERATOR, ID);
        generators.register("level_1_v1", () -> dev.industrialthreshold.worldgen.WarehouseGenerator.TYPE);
        generators.register("deep_v1", () -> dev.industrialthreshold.worldgen.DeepGenerator.TYPE);
        generators.register("level_0_v1", () -> dev.industrialthreshold.worldgen.LevelZeroGenerator.TYPE);
        generators.register(bus);
        for (var block : java.util.List.of(WALLPAPER, CARPET, TILE, TUBE, CABINET, PIPE, CONSOLE)) {
            ITEMS.registerSimpleBlockItem(block);
        }
        ITEMS.registerSimpleBlockItem(STRAINER);
        ITEMS.registerSimpleBlockItem(BUS);
        ITEMS.registerSimpleBlockItem(COIL);
        ITEMS.registerSimpleBlockItem(CROWN);
        ITEMS.registerSimpleBlockItem(RELAY);
        ITEMS.registerSimpleBlockItem(DRILL);
        ITEMS.registerSimpleBlockItem(SUPPRESSOR);
        ITEMS.registerSimpleBlockItem(LAB);
        ITEMS.registerSimpleBlockItem(SAMPLE_BENCH);
        ITEMS.registerSimpleBlockItem(GATEWAY);
        ITEMS.registerSimpleBlockItem(PORT);
        ITEMS.registerSimpleBlockItem(ANCHOR);
        ITEMS.registerSimpleBlockItem(THRESHOLD);
        ITEMS.registerSimpleBlockItem(SOURCE);
        ITEMS.registerSimpleBlockItem(SINK);
        ExpeditionSounds.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register("expedition", () -> CreativeModeTab.builder()
                .title(net.minecraft.network.chat.Component.translatable("itemGroup.industrial_threshold.expedition"))
                .icon(SCANNER::toStack)
                .displayItems((parameters, output) -> ITEMS.getEntries().forEach(item -> output.accept(item.get())))
                .build());
        TABS.register(bus);
        MOBS.register(bus);
        bus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) ->
                event.put(WATCHER.get(), dev.industrialthreshold.entity.PhaseWatcher.attributes().build()));
        bus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) -> {
            e.put(ARCHITECT.get(), SurveyContact.attributes(true).build());
            e.put(DUSK.get(), SurveyContact.attributes(false).build());
        });
        MENUS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(IndustrialThreshold::capabilities);
        bus.addListener(IndustrialThreshold::creativeItems);
        if (!Boolean.getBoolean("neoforge.gameTestServer")) {
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.HomePowerTest.class));
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.LevelZeroTests.class));
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.worldgen.OfficeDriftTests.class));
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.worldgen.LandscapeDriftTests.class));
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.WatcherBehaviour.class));
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.WarehouseTravelTests.class));
        }
        if (Boolean.getBoolean("industrial_threshold.originTest"))
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.OriginTests.class));
        if (Boolean.getBoolean("industrial_threshold.deepSurveyTest"))
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.DeepSurveyTests.class));
        if (!System.getProperty("industrial_threshold.survey", "").isEmpty()) {
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.SurveyTests.class));
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.ExplorationTest.class));
        }
        if (!System.getProperty("industrial_threshold.gatewayRestart", "").isEmpty()) {
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.GatewayRestartTest.class));
        }
        if (Boolean.getBoolean("industrial_threshold.sqLoad")) {
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.SqLoadTest.class));
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.SqCoalStart.class));
            bus.addListener((RegisterGameTestsEvent event) -> event.register(dev.industrialthreshold.gametest.SqFieldExpedition.class));
        }
        if (Boolean.getBoolean("industrial_threshold.sqTest")) {
            bus.addListener((RegisterGameTestsEvent event) ->
                    event.register(SqTests.class));
        }
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, THRESHOLD_ENTITY.get(),
                (be, side) -> be.getLevel() instanceof ServerLevel ? be : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, SUPPRESSOR_ENTITY.get(),
                (be, side) -> be.getLevel() instanceof ServerLevel ? be : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, NODE.get(), (be, side) -> be.getLevel() instanceof ServerLevel ? be : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, DRIVE.get(), (be, side) -> be.getLevel() instanceof ServerLevel ? be : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, LAB_ENTITY.get(),
                (be, side) -> be.getLevel() instanceof ServerLevel ? be : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ANCHOR_ENTITY.get(),
                (be, side) -> be.getLevel() instanceof ServerLevel ? be : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, GATEWAY_ENTITY.get(),
                (be, side) -> be.getLevel() instanceof ServerLevel ? be : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PORT_ENTITY.get(), (be, side) ->
                be.getLevel() instanceof ServerLevel && side == be.getBlockState()
                        .getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING).getOpposite() ? be : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, BENCH.get(),
                (be, side) -> be.getLevel() instanceof ServerLevel ? be : null);
    }

    private static void creativeItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(JOURNAL.get());
            event.accept(SCANNER.get());
            event.accept(THRESHOLD.get());
            event.accept(ANCHOR.get());
            event.accept(STRAINER.get());
            event.accept(BUS.get());
            event.accept(COIL.get());
            event.accept(CROWN.get());
            event.accept(RELAY.get());
            event.accept(DRILL.get());
            event.accept(LAB.get());
            event.accept(SAMPLE_BENCH.get());
            event.accept(SUPPRESSOR.get());
            event.accept(PHASE_CRYSTAL.get());
            event.accept(GATEWAY.get());
            event.accept(PORT.get());
        }
        if (event.getTabKey() == CreativeModeTabs.OP_BLOCKS && event.hasPermissions()) {
            event.accept(SOURCE.get());
            event.accept(SINK.get());
        }
    }
}
