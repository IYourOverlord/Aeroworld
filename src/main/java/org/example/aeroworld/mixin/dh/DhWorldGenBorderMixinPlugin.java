package org.example.aeroworld.mixin.dh;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class DhWorldGenBorderMixinPlugin implements IMixinConfigPlugin
{
	private static final String DH_DETECTOR_CLASS =
			"com.seibel.distanthorizons.core.Initializer";

	private boolean distantHorizonsPresent;

	@Override
	public void onLoad(String mixinPackage)
	{
		boolean present;
		try
		{
			Class.forName(DH_DETECTOR_CLASS, false, this.getClass().getClassLoader());
			present = true;
		}
		catch (Throwable t)
		{
			present = false;
		}
		this.distantHorizonsPresent = present && !Boolean.getBoolean("aeroworld.dhOff");
	}

	@Override
	public String getRefMapperConfig() { return null; }

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName)
	{
		if (mixinClassName.endsWith(".CanQueueStatsMixin") && !Boolean.getBoolean("aeroworld.dhStatsMixins"))
		{
			return false;
		}
		if ((mixinClassName.endsWith(".PropagateStatsMixin") || mixinClassName.endsWith(".AdjReadStatsMixin") || mixinClassName.endsWith(".ReloadStatsMixin")) && !Boolean.getBoolean("aeroworld.dhPoolStats"))
		{
			return false;
		}
		if (mixinClassName.endsWith(".LeanRingMixin") && !Boolean.getBoolean("aeroworld.dhLeanRing") && !Boolean.getBoolean("aeroworld.dhPoolStats"))
		{
			return false;
		}
		if (mixinClassName.endsWith(".ReloadCoalesceMixin") && Long.getLong("aeroworld.dhReloadQuietMs", 2500L) <= 0)
		{
			return false;
		}
		return this.distantHorizonsPresent;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) { }

	@Override
	public List<String> getMixins() { return null; }

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }
}
