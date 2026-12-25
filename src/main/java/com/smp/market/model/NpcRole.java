package com.smp.market.model;

import net.minecraft.util.Identifier;

public enum NpcRole {
    MALAKOR(
        "malakor",
        "Malakor · Thương Nhân Quặng",
        "Malakor",
        "Thu mua & bán khoáng sản",
        "§6✦ Malakor · Thương Nhân Quặng",
        true,
        false,
        new Identifier("smp_market", "textures/entity/malakor.png"),
        new Identifier("smp_market", "textures/gui/portrait_malakor.png"),
        0x2EC4B6
    ),
    GARMOND(
        "garmond",
        "Garmond · Đại Thương Nhân Quân Giới",
        "Garmond",
        "Chuyên vũ khí & giáp rèn",
        "§c⚔ Garmond · Đại Thương Nhân Quân Giới",
        true,
        true,
        new Identifier("smp_market", "textures/entity/garmond.png"),
        new Identifier("smp_market", "textures/gui/portrait_garmond.png"),
        0xD8AA46
    ),
    MARGARET(
        "margaret",
        "Margaret · Lái Buôn Nông Sản",
        "Margaret",
        "CHỈ THU MUA nông sản tươi",
        "§a❦ Margaret · Lái Buôn Nông Sản",
        false,
        false,
        new Identifier("smp_market", "textures/entity/margaret.png"),
        new Identifier("smp_market", "textures/gui/portrait_margaret.png"),
        0xE5B84B
    ),
    CORVUS(
        "corvus",
        "Corvus · Lão Ngư Thương Hội",
        "Corvus",
        "T5 miễn thuế (giá gốc) · T1–T3 lô ×10",
        "§b⚓ Corvus · Lão Ngư Thương Hội",
        true,
        false,
        new Identifier("smp_market", "textures/entity/corvus.png"),
        new Identifier("smp_market", "textures/gui/portrait_corvus.png"),
        0x36BAF2
    ),
    ELENA(
        "elena",
        "Elena · Tiếp Tân Hội Quán",
        "Elena",
        "Lễ tân & hướng dẫn Lục Bảo Hội Quán",
        "§2⚜ §aElena · Tiếp Tân Hội Quán",
        false,
        false,
        new Identifier("smp_market", "textures/entity/elena.png"),
        new Identifier("smp_market", "textures/gui/portrait_elena.png"),
        0x2B7A63
    );

    public final String id;
    public final String title;
    public final String shortName;
    public final String subtitle;
    public final String formattedNameTag;
    public final boolean allowsBuyingFromNpc;
    public final boolean supportsForgeQuality;
    public final Identifier skinTexture;
    public final Identifier portraitTexture;
    public final int accentColor;

    NpcRole(
        String id,
        String title,
        String shortName,
        String subtitle,
        String formattedNameTag,
        boolean allowsBuyingFromNpc,
        boolean supportsForgeQuality,
        Identifier skinTexture,
        Identifier portraitTexture,
        int accentColor
    ) {
        this.id = id;
        this.title = title;
        this.shortName = shortName;
        this.subtitle = subtitle;
        this.formattedNameTag = formattedNameTag;
        this.allowsBuyingFromNpc = allowsBuyingFromNpc;
        this.supportsForgeQuality = supportsForgeQuality;
        this.skinTexture = skinTexture;
        this.portraitTexture = portraitTexture;
        this.accentColor = accentColor;
    }

    public static NpcRole byId(String id) {
        if (id == null) {
            return MALAKOR;
        }
        String norm = id.trim().toLowerCase(java.util.Locale.ROOT);
        for (NpcRole role : values()) {
            if (role.id.equals(norm)) {
                return role;
            }
        }
        return null;
    }
}
