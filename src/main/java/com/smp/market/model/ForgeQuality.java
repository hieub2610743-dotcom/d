package com.smp.market.model;

public enum ForgeQuality {
    STANDARD("standard", "Chuẩn", "Chuẩn", 0x6D4E35, 0xE8D7B5, 0),
    DEFECT("defect", "Lỗi", "Lỗi", 0x8F1D1D, 0xF2CBC4, 1),
    FINE("fine", "Tinh xảo", "Tinh xảo", 0x1D5C8C, 0xC8E2F5, 2),
    LEGENDARY("legendary", "★ HT", "Huyền thoại", 0xFFE178, 0x3A280A, 3);

    public final String id;
    public final String shortLabel;
    public final String displayName;
    public final int textColor;
    public final int bgColor;
    public final int order;

    ForgeQuality(String id, String shortLabel, String displayName, int textColor, int bgColor, int order) {
        this.id = id;
        this.shortLabel = shortLabel;
        this.displayName = displayName;
        this.textColor = textColor;
        this.bgColor = bgColor;
        this.order = order;
    }

    public static ForgeQuality byId(String id) {
        if (id == null) {
            return STANDARD;
        }
        String norm = id.trim().toLowerCase();
        for (ForgeQuality q : values()) {
            if (q.id.equals(norm)) {
                return q;
            }
        }
        return STANDARD;
    }
}
