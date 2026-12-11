package dev.feks.vestcrafts;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(VestCrafts.MODID)
public class VestCrafts {
    public static final String MODID = "vestcrafts";
    public static final Logger LOGGER = LogUtils.getLogger();

    public VestCrafts(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("[VestCrafts] loaded: survival crafting recipes for Vestalihy scopes");
    }
}
