package dev.sprayart.mc;

//? if >=1.21.2 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
*///?}
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
//? if <1.21
/*import net.minecraft.world.InteractionHand;*/
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
//? if >=26.4 {
/*import net.minecraft.world.level.block.sounds.BlockSoundSets;
*///?} else
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/** Where players fill the can in their hand with colors of their own. */
public final class MixingBench extends Block {
    /** Its name within the mod. */
    public static final String PATH = "color_mixing_bench";
    /** How far from a player's feet its middle may be, in blocks, which is farther than they reach in Creative. */
    private static final int NEAR = 8;
    /** Where each player used one last, on the server. */
    private static final Map<Player, BlockPos> USED = new WeakHashMap<>();
    private static Block block;
    private static Item item;

    private MixingBench(Properties properties) {
        super(properties);
    }

    /** Creates the block, once, when the loader registers it. */
    public static Block create() {
        Properties wood = Properties.of().strength(2.5F).mapColor(MapColor.WOOD)
            //? if >=26.4 {
            /*.sound(BlockSoundSets.WOOD);
            *///?} else
            .sound(SoundType.WOOD);
        //? if >=1.21.2
        /*wood.setId(ResourceKey.create(Registries.BLOCK, PaintItem.id(PATH)));*/
        block = new MixingBench(wood);
        return block;
    }

    /** Creates its item, once, after the block. */
    public static Item createItem() {
        Item.Properties properties = new Item.Properties();
        //? if >=1.21.2
        /*properties.setId(ResourceKey.create(Registries.ITEM, PaintItem.id(PATH))).useBlockDescriptionPrefix();*/
        item = new BlockItem(block, properties);
        return item;
    }

    public static Item item() {
        return item;
    }

    /** Whether there is one at that place, and the player still at it. */
    public static boolean isAt(Player player, BlockPos pos) {
        return Ships.middle(player.level(), pos).closerThan(player.position(), NEAR)
            && player.level().getBlockState(pos).is(block);
    }

    /** Whether a player on the server is still at the one that they used last. */
    static boolean isInUse(ServerPlayer player) {
        BlockPos pos = USED.get(player);
        return pos != null && isAt(player, pos);
    }

    private static InteractionResult open(Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) {
            ClientLink.openBench(pos);
        } else {
            USED.put(player, pos);
        }
        return InteractionResult.SUCCESS;
    }

    //? if >=1.21 {
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
        BlockHitResult hit) {
        return open(level, pos, player);
    }
    //?} else {
    /*@Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
        BlockHitResult hit) {
        return open(level, pos, player);
    }
    *///?}
}
