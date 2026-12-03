package org.example.aeroworld.mixin.dh;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Делает конфиг миксинов на Distant Horizons мягкой зависимостью.
 * Если класс DH недоступен в classpath (мод не установлен), миксин
 * вообще не пытается применяться — никаких ClassNotFoundException
 * ни при загрузке, ни при трансформации.
 */
public final class DhWorldGenBorderMixinPlugin implements IMixinConfigPlugin
{
	/**
	 * Класс DH, используемый ТОЛЬКО для обнаружения наличия Distant Horizons
	 * на classpath. Это НЕ класс-таргет ни одного из наших миксинов.
	 *
	 * ВАЖНО: нельзя использовать здесь {@code DhChunkGenerator_neoforge}
	 * (таргет {@code BatchGenerationEnvironmentNeoforgeMixin}): вызов
	 * {@code Class.forName(name, false, ...)} в onLoad() полностью загружает
	 * (линкует) класс до того, как Mixin успеет применить трансформацию, из-за
	 * чего таргет оказывается "загружен слишком рано"
	 * ("Critical problem ... loaded too early") и инжекты не срабатывают.
	 * Обнаруживаем DH по не-таргетному классу {@code core.Initializer}.
	 */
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
		// -Daeroworld.dhOff=true: все DH-миксины Aeroworld не применяются (чтобы запустить рядом другой мод на DH, например SeedGen).
		this.distantHorizonsPresent = present && !Boolean.getBoolean("aeroworld.dhOff");
	}

	@Override
	public String getRefMapperConfig() { return null; }

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName)
	{
		// Измерительный миксин этапа 4 включается только флагом -Daeroworld.dhStatsMixins=true (по умолчанию выключен).
		if (mixinClassName.endsWith(".CanQueueStatsMixin") && !Boolean.getBoolean("aeroworld.dhStatsMixins"))
		{
			return false;
		}
		// Измерительные миксины пропагатора, чтений соседей и перезагрузок секций только при -Daeroworld.dhPoolStats=true.
		if ((mixinClassName.endsWith(".PropagateStatsMixin") || mixinClassName.endsWith(".AdjReadStatsMixin") || mixinClassName.endsWith(".ReloadStatsMixin")) && !Boolean.getBoolean("aeroworld.dhPoolStats"))
		{
			return false;
		}
		// Лёгкие чанки кольца батча DH: только при -Daeroworld.dhLeanRing=true, либо при -Daeroworld.dhPoolStats=true (замер стадии ring).
		if (mixinClassName.endsWith(".LeanRingMixin") && !Boolean.getBoolean("aeroworld.dhLeanRing") && !Boolean.getBoolean("aeroworld.dhPoolStats"))
		{
			return false;
		}
		// Склейка перезагрузок секций (этап 5б): по умолчанию включена (2500 мс, как в AeroReloadCoalescer), -Daeroworld.dhReloadQuietMs=0 выключает.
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
