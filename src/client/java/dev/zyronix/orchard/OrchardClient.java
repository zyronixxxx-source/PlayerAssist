package dev.zyronix.orchard;

import net.fabricmc.api.ClientModInitializer;

/**
 * Client entrypoint for the Orchard 26.2 reconstruction.
 * The original 1.21.11 JAR contains obfuscated bytecode, not source.
 */
public final class OrchardClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        System.out.println("[Orchard] 26.2 client scaffold loaded.");
    }
}
