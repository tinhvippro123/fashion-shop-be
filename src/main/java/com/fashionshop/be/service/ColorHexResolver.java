package com.fashionshop.be.service;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;

/**
 * Single Responsibility Component:
 * Resolves Vietnamese and English fashion color names into accurate Hex codes.
 */
@Component
public class ColorHexResolver {

    private static final Map<String, String> DEFAULT_COLOR_HEX = Map.ofEntries(
            Map.entry("đen", "#111111"),
            Map.entry("den", "#111111"),
            Map.entry("black", "#111111"),
            Map.entry("trắng", "#FFFFFF"),
            Map.entry("trang", "#FFFFFF"),
            Map.entry("white", "#FFFFFF"),
            Map.entry("trắng sữa", "#F5F5F0"),
            Map.entry("trang sua", "#F5F5F0"),
            Map.entry("kem", "#FFF4D4"),
            Map.entry("cream", "#FFF4D4"),
            Map.entry("be", "#D8C7B0"),
            Map.entry("beige", "#D8C7B0"),
            Map.entry("be vàng", "#E6C587"),
            Map.entry("be vang", "#E6C587"),
            Map.entry("be sữa", "#EFE5D5"),
            Map.entry("be sua", "#EFE5D5"),
            Map.entry("đỏ", "#C92A2A"),
            Map.entry("do", "#C92A2A"),
            Map.entry("red", "#C92A2A"),
            Map.entry("đỏ tươi", "#E02020"),
            Map.entry("do tuoi", "#E02020"),
            Map.entry("đỏ đô", "#800020"),
            Map.entry("do do", "#800020"),
            Map.entry("đỏ mận", "#5B1E31"),
            Map.entry("do man", "#5B1E31"),
            Map.entry("đỏ rượu", "#67162E"),
            Map.entry("do ruou", "#67162E"),
            Map.entry("đỏ ruby", "#A61C1C"),
            Map.entry("do ruby", "#A61C1C"),
            Map.entry("hồng", "#F2A6B3"),
            Map.entry("hong", "#F2A6B3"),
            Map.entry("pink", "#F2A6B3"),
            Map.entry("hồng phấn", "#FFC0CB"),
            Map.entry("hong phan", "#FFC0CB"),
            Map.entry("hồng pastel", "#F9D5DC"),
            Map.entry("hong pastel", "#F9D5DC"),
            Map.entry("hồng đất", "#B86B77"),
            Map.entry("hong dat", "#B86B77"),
            Map.entry("hồng cánh sen", "#D81B60"),
            Map.entry("hong canh sen", "#D81B60"),
            Map.entry("vàng", "#F5C542"),
            Map.entry("vang", "#F5C542"),
            Map.entry("yellow", "#F5C542"),
            Map.entry("vàng chanh", "#F4E04D"),
            Map.entry("vang chanh", "#F4E04D"),
            Map.entry("vàng mù tạt", "#E1AD01"),
            Map.entry("vang mu tat", "#E1AD01"),
            Map.entry("xanh navy", "#1B365D"),
            Map.entry("navy", "#1B365D"),
            Map.entry("xanh tím than", "#232B3E"),
            Map.entry("xanh tim than", "#232B3E"),
            Map.entry("tím than", "#3B234A"),
            Map.entry("tim than", "#3B234A"),
            Map.entry("xanh đen", "#0F172A"),
            Map.entry("xanh den", "#0F172A"),
            Map.entry("xanh dương", "#2563EB"),
            Map.entry("xanh duong", "#2563EB"),
            Map.entry("blue", "#2563EB"),
            Map.entry("xanh coban", "#0047AB"),
            Map.entry("xanh da trời", "#6BA4FF"),
            Map.entry("xanh da troi", "#6BA4FF"),
            Map.entry("xanh baby", "#89CFF0"),
            Map.entry("xanh rêu", "#4A5D4E"),
            Map.entry("xanh reu", "#4A5D4E"),
            Map.entry("xanh lá", "#198754"),
            Map.entry("xanh la", "#198754"),
            Map.entry("green", "#198754"),
            Map.entry("xanh bơ", "#9DB672"),
            Map.entry("xanh bo", "#9DB672"),
            Map.entry("xanh mint", "#8FE3D4"),
            Map.entry("xanh ngọc", "#20B2AA"),
            Map.entry("xanh ngoc", "#20B2AA"),
            Map.entry("xanh oliu", "#6B7A40"),
            Map.entry("xám", "#9CA3AF"),
            Map.entry("xam", "#9CA3AF"),
            Map.entry("gray", "#9CA3AF"),
            Map.entry("grey", "#9CA3AF"),
            Map.entry("xám nhạt", "#E5E7EB"),
            Map.entry("xam nhat", "#E5E7EB"),
            Map.entry("xám đậm", "#374151"),
            Map.entry("xam dam", "#374151"),
            Map.entry("ghi", "#6B7280"),
            Map.entry("nâu", "#6F4E37"),
            Map.entry("nau", "#6F4E37"),
            Map.entry("brown", "#6F4E37"),
            Map.entry("nâu tây", "#A67B5B"),
            Map.entry("nau tay", "#A67B5B"),
            Map.entry("nâu bò", "#C17737"),
            Map.entry("nau bo", "#C17737"),
            Map.entry("nâu socola", "#382216"),
            Map.entry("nau socola", "#382216"),
            Map.entry("nâu cà phê", "#4A3728"),
            Map.entry("nau ca phe", "#4A3728"),
            Map.entry("cam", "#FD7E14"),
            Map.entry("orange", "#FD7E14"),
            Map.entry("cam cháy", "#BF4611"),
            Map.entry("cam chay", "#BF4611"),
            Map.entry("cam đất", "#CF6943"),
            Map.entry("cam dat", "#CF6943"),
            Map.entry("cam san hô", "#FF7F66"),
            Map.entry("cam san ho", "#FF7F66"),
            Map.entry("tím", "#7952B3"),
            Map.entry("tim", "#7952B3"),
            Map.entry("purple", "#7952B3"),
            Map.entry("tím pastel", "#C3B1E1"),
            Map.entry("tím huế", "#581845")
    );

    public String resolveColorHex(String name) {
        if (name == null || name.isBlank()) return "#111111";
        String clean = name.trim().toLowerCase(Locale.ROOT);
        if (DEFAULT_COLOR_HEX.containsKey(clean)) {
            return DEFAULT_COLOR_HEX.get(clean);
        }

        if (clean.contains("be vàng") || clean.contains("be vang")) return "#E6C587";
        if (clean.contains("be sữa") || clean.contains("be sua")) return "#EFE5D5";
        if (clean.contains("kem") || clean.contains("cream")) return "#FFF4D4";
        if (clean.contains("be") || clean.contains("beige")) return "#D8C7B0";

        if (clean.contains("đỏ đô") || clean.contains("do do") || clean.contains("ruby")) return "#800020";
        if (clean.contains("đỏ mận") || clean.contains("do man") || clean.contains("rượu") || clean.contains("ruou")) return "#5B1E31";
        if (clean.contains("hồng đất") || clean.contains("hong dat")) return "#B86B77";
        if (clean.contains("hồng phấn") || clean.contains("hong phan")) return "#FFC0CB";
        if (clean.contains("hồng pastel") || clean.contains("hong pastel")) return "#F9D5DC";
        if (clean.contains("cánh sen") || clean.contains("canh sen")) return "#D81B60";
        if (clean.contains("hồng") || clean.contains("hong") || clean.contains("pink")) return "#F2A6B3";
        if (clean.contains("đỏ") || clean.contains("do") || clean.contains("red")) return "#C92A2A";

        if (clean.contains("xanh tím than") || clean.contains("xanh tim than")) return "#232B3E";
        if (clean.contains("tím than") || clean.contains("tim than")) return "#3B234A";
        if (clean.contains("xanh đen") || clean.contains("xanh den")) return "#0F172A";
        if (clean.contains("navy")) return "#1B365D";
        if (clean.contains("coban") || clean.contains("cobalt")) return "#0047AB";
        if (clean.contains("da trời") || clean.contains("da troi") || clean.contains("baby")) return "#6BA4FF";

        if (clean.contains("xanh bơ") || clean.contains("xanh bo")) return "#9DB672";
        if (clean.contains("xanh mint") || clean.contains("mint")) return "#8FE3D4";
        if (clean.contains("xanh ngọc") || clean.contains("ngoc")) return "#20B2AA";
        if (clean.contains("rêu") || clean.contains("reu") || clean.contains("oliu")) return "#4A5D4E";
        if (clean.contains("lá") || clean.contains("la")) return "#198754";
        if (clean.contains("xanh") || clean.contains("blue")) return "#2563EB";

        if (clean.contains("nâu tây") || clean.contains("nau tay")) return "#A67B5B";
        if (clean.contains("nâu bò") || clean.contains("nau bo")) return "#C17737";
        if (clean.contains("socola") || clean.contains("chocolate")) return "#382216";
        if (clean.contains("nâu") || clean.contains("nau") || clean.contains("brown")) return "#6F4E37";

        if (clean.contains("cam cháy") || clean.contains("cam chay")) return "#BF4611";
        if (clean.contains("cam đất") || clean.contains("cam dat")) return "#CF6943";
        if (clean.contains("san hô") || clean.contains("san ho")) return "#FF7F66";
        if (clean.contains("cam")) return "#FD7E14";

        if (clean.contains("chanh")) return "#F4E04D";
        if (clean.contains("mù tạt") || clean.contains("mu tat")) return "#E1AD01";
        if (clean.contains("vàng") || clean.contains("vang")) return "#F5C542";

        if (clean.contains("trắng sữa") || clean.contains("trang sua")) return "#F5F5F0";
        if (clean.contains("trắng") || clean.contains("trang") || clean.contains("white")) return "#FFFFFF";
        if (clean.contains("đen") || clean.contains("den") || clean.contains("black")) return "#111111";
        if (clean.contains("xám đậm") || clean.contains("xam dam")) return "#374151";
        if (clean.contains("xám nhạt") || clean.contains("xam nhat")) return "#E5E7EB";
        if (clean.contains("xám") || clean.contains("xam") || clean.contains("ghi")) return "#9CA3AF";
        if (clean.contains("tím") || clean.contains("tim")) return "#7952B3";

        return "#8C8C8C";
    }
}
