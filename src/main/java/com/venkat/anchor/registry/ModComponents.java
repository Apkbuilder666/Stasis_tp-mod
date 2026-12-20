package com.venkat.anchor.registry;

import com.venkat.anchor.AnchorMod;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModComponents {
	/**
	 * anchor:linked_anchor - the anchor a Teleport Rod is bound to.
	 * Persistent (saved with the item stack via codec) and network-synced (stream codec),
	 * so it survives relogs, dropped items and container moves.
	 */
	public static final DataComponentType<GlobalPos> LINKED_ANCHOR = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			AnchorMod.id("linked_anchor"),
			DataComponentType.<GlobalPos>builder()
					.persistent(GlobalPos.CODEC)
					.networkSynchronized(GlobalPos.STREAM_CODEC)
					.build()
	);

	private ModComponents() {
	}

	public static void init() {
		// Class loading triggers registration.
	}
}
