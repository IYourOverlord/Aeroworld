package org.example.aeroworld.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record AeroWorldSettings(
        Layer2Settings layer2,
        Layer3Settings layer3,
        Layer4Settings layer4,
        DhOverrideSettings dhOverride
) {
    public AeroWorldSettings(Layer2Settings layer2, Layer3Settings layer3, Layer4Settings layer4) {
        this(layer2, layer3, layer4, DhOverrideSettings.DEFAULT);
    }

    public static final AeroWorldSettings DEFAULT = new AeroWorldSettings(
            Layer2Settings.DEFAULT,
            Layer3Settings.DEFAULT,
            Layer4Settings.DEFAULT,
            DhOverrideSettings.DEFAULT
    );

    public static final Codec<AeroWorldSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Layer2Settings.CODEC.optionalFieldOf("layer2", Layer2Settings.DEFAULT)
                    .forGetter(AeroWorldSettings::layer2),
            Layer3Settings.CODEC.optionalFieldOf("layer3", Layer3Settings.DEFAULT)
                    .forGetter(AeroWorldSettings::layer3),
            Layer4Settings.CODEC.optionalFieldOf("layer4", Layer4Settings.DEFAULT)
                    .forGetter(AeroWorldSettings::layer4),
            DhOverrideSettings.CODEC.optionalFieldOf("dh_override", DhOverrideSettings.DEFAULT)
                    .forGetter(AeroWorldSettings::dhOverride)
    ).apply(instance, AeroWorldSettings::new));
}
