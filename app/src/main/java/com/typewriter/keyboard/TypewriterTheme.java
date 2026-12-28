package com.typewriter.keyboard;

import android.graphics.Color;
import java.util.Arrays;
import java.util.List;

/**
 * 53 handcrafted vintage, modern & cinematic dark mechanical typewriter color themes
 * (26 Classic + 27 original fan-inspired Cinematic Dark palettes)
 * plus 12 customizable Backspace enamel key accents!
 */
public class TypewriterTheme {
    public final String id, name, shortName, tag;
    public final int deckTop, deckBottom, toolbarBg, toolbarBorder, text, muted;
    public final int rimLight, rimMid, rimDark, capCenter, capEdge, capBorder, keyInk;
    public final int bsTop, bsMid, bsBottom, bsInk;
    public final int leverLight, leverMid, leverDark, leverShadow;
    public final int slotBg, slotEdge, springLight, springDark;
    public final int drawerBg, drawerCard, drawerBorder;
    public final int accent, accentSoft, accentInk, homeBar, popupBg;
    public final boolean isDark;

    public TypewriterTheme(
            String id, String name, String shortName, String tag,
            int deckTop, int deckBottom, int toolbarBg, int toolbarBorder,
            int text, int muted, int rimLight, int rimMid, int rimDark,
            int capCenter, int capEdge, int capBorder, int keyInk,
            int bsTop, int bsMid, int bsBottom, int bsInk,
            int leverLight, int leverMid, int leverDark, int leverShadow,
            int slotBg, int slotEdge, int springLight, int springDark,
            int drawerBg, int drawerCard, int drawerBorder,
            int accent, int accentSoft, int accentInk,
            int homeBar, int popupBg, boolean isDark
    ) {
        this.id = id; this.name = name; this.shortName = shortName; this.tag = tag;
        this.deckTop = deckTop; this.deckBottom = deckBottom; this.toolbarBg = toolbarBg; this.toolbarBorder = toolbarBorder;
        this.text = text; this.muted = muted; this.rimLight = rimLight; this.rimMid = rimMid; this.rimDark = rimDark;
        this.capCenter = capCenter; this.capEdge = capEdge; this.capBorder = capBorder; this.keyInk = keyInk;
        this.bsTop = bsTop; this.bsMid = bsMid; this.bsBottom = bsBottom; this.bsInk = bsInk;
        this.leverLight = leverLight; this.leverMid = leverMid; this.leverDark = leverDark; this.leverShadow = leverShadow;
        this.slotBg = slotBg; this.slotEdge = slotEdge; this.springLight = springLight; this.springDark = springDark;
        this.drawerBg = drawerBg; this.drawerCard = drawerCard; this.drawerBorder = drawerBorder;
        this.accent = accent; this.accentSoft = accentSoft; this.accentInk = accentInk;
        this.homeBar = homeBar; this.popupBg = popupBg; this.isDark = isDark;
    }

    public static class BackspaceAccent {
        public final String id, label;
        public final int top, mid, bottom, ink;
        public BackspaceAccent(String id, String label, int top, int mid, int bottom, int ink) {
            this.id = id; this.label = label; this.top = top; this.mid = mid; this.bottom = bottom; this.ink = ink;
        }
    }

    private static int c(String hex) { return Color.parseColor(hex); }

    public static final List<TypewriterTheme> ALL = Arrays.asList(
        // 1. Classic Ivory (Photo match)
        new TypewriterTheme("ivory", "Classic Ivory", "Ivory", "Photo match",
            c("#F1F2F5"), c("#DFE2E8"), c("#F7F8FA"), c("#181C2418"), c("#1C2026"), c("#5A6370"),
            c("#FBFDFD"), c("#C2C9D2"), c("#727B87"), c("#FFFFFF"), c("#E6E9EF"), c("#482D3440"), c("#1A1E24"),
            c("#FF5A4C"), c("#F03224"), c("#C91C11"), c("#1D0907"),
            c("#E7EBF0"), c("#8E97A3"), c("#49505B"), c("#42141A24"), c("#262B33"), c("#CFD5DD"), c("#EEF2F6"), c("#434A54"),
            c("#F4F5F8"), c("#FFFFFF"), c("#1A181E28"), c("#0D9488"), c("#220D9488"), c("#0F766E"),
            c("#6B1C2026"), c("#FFFFFF"), false),
        // 2. Midnight Obsidian
        new TypewriterTheme("obsidian", "Midnight Obsidian", "Obsidian", "Dark matte",
            c("#1B1D22"), c("#0F1014"), c("#181B21"), c("#14FFFFFF"), c("#F0F2F5"), c("#98A2B3"),
            c("#68707D"), c("#3F4652"), c("#171A20"), c("#353942"), c("#181A1F"), c("#24FFFFFF"), c("#F3F5F8"),
            c("#FF574B"), c("#D9261B"), c("#9D120A"), c("#1A0605"),
            c("#727B8A"), c("#3A404B"), c("#15181D"), c("#99000000"), c("#07080A"), c("#4E5664"), c("#7E8796"), c("#1B1E24"),
            c("#17191F"), c("#22262E"), c("#1AFFFFFF"), c("#F43F5E"), c("#2EF43F5E"), c("#FDA4AF"),
            c("#6BF0F2F5"), c("#2A2E38"), true),
        // 3. Vintage Brass
        new TypewriterTheme("brass", "Vintage Brass", "Brass", "Antique gold",
            c("#EFE6D4"), c("#D9C8AA"), c("#F5ECDB"), c("#244A3418"), c("#2E2011"), c("#6E5840"),
            c("#F9E9BD"), c("#C9A65D"), c("#6D501F"), c("#FFFAF0"), c("#E5D5B7"), c("#565E421A"), c("#2B1D0F"),
            c("#E26E48"), c("#BD4121"), c("#8F2810"), c("#250904"),
            c("#E2C992"), c("#8E7346"), c("#4A3A1E"), c("#473A280E"), c("#2A1F10"), c("#CCB079"), c("#E9D4A6"), c("#4A391F"),
            c("#EBE1CD"), c("#FBF6EC"), c("#244A3418"), c("#B45309"), c("#24B45309"), c("#92400E"),
            c("#6B2E2011"), c("#FFFAF0"), false),
        // 4. Rose Gold Blush
        new TypewriterTheme("rosegold", "Rose Gold Blush", "Rose Gold", "Pearl blush",
            c("#F9ECEF"), c("#E8CDD5"), c("#FAF1F4"), c("#1F72384A"), c("#45232E"), c("#825A67"),
            c("#FCE5DE"), c("#D9A79C"), c("#87554B"), c("#FFFAFB"), c("#EEDBE1"), c("#47824A58"), c("#3F1D28"),
            c("#F05A7D"), c("#CC2B57"), c("#9A1A3D"), c("#270710"),
            c("#E8C7BE"), c("#A8827A"), c("#5C403A"), c("#38602C3A"), c("#3B2229"), c("#DCBAB3"), c("#F0D2CA"), c("#5E423C"),
            c("#F6E6EB"), c("#FFFAFB"), c("#1F72384A"), c("#BE185D"), c("#1FBE185D"), c("#9D174D"),
            c("#5C45232E"), c("#FFFAFB"), false),
        // 5. Matcha Sage
        new TypewriterTheme("sage", "Matcha Sage", "Sage", "Botanical",
            c("#DDE6DA"), c("#C1CDBC"), c("#E8EFE6"), c("#1F243826"), c("#1F3322"), c("#516653"),
            c("#F3F7F2"), c("#B7C5B4"), c("#5E6D5B"), c("#FCFDF9"), c("#DFE6D7"), c("#47364A36"), c("#1D3020"),
            c("#E47D5A"), c("#C85231"), c("#9C3419"), c("#240904"),
            c("#D7E0D5"), c("#7F8E7D"), c("#414D3F"), c("#3D1C2A1E"), c("#223023"), c("#C0CEC0"), c("#E0E8DE"), c("#3F4B3E"),
            c("#DDE5DA"), c("#F8FBF6"), c("#1F243826"), c("#3F6212"), c("#213F6212"), c("#365314"),
            c("#661F3322"), c("#FCFDF9"), false),
        // 6. Royal Navy
        new TypewriterTheme("navy", "Royal Navy", "Navy", "Navy & gold",
            c("#162441"), c("#0B1324"), c("#15223E"), c("#29E2C680"), c("#F3EEDD"), c("#9EB0D0"),
            c("#F3E0AD"), c("#C3A45F"), c("#5D4920"), c("#263960"), c("#111C33"), c("#3DE8CF98"), c("#F8F2E1"),
            c("#FF6B57"), c("#DE3B28"), c("#A61E12"), c("#220604"),
            c("#E0C688"), c("#7D6B42"), c("#2C2414"), c("#8C000000"), c("#050A14"), c("#9B8451"), c("#E4CC92"), c("#332A16"),
            c("#111C33"), c("#1B2B4A"), c("#29E2C680"), c("#D97706"), c("#33F59E0B"), c("#FCD34D"),
            c("#6BF3EEDD"), c("#22345A"), true),
        // 7. Cyber Cyan
        new TypewriterTheme("cyber", "Cyber Cyan", "Cyan", "Anodized",
            c("#101B24"), c("#070D12"), c("#0E1821"), c("#2E22D3EE"), c("#E6FBFF"), c("#7AA7B5"),
            c("#B5F3FC"), c("#3AA6B8"), c("#133C46"), c("#1D313D"), c("#0C171D"), c("#4067E8F9"), c("#ECFEFF"),
            c("#FF6B6B"), c("#E11D48"), c("#9F1239"), c("#25040C"),
            c("#7EDEE9"), c("#316975"), c("#10282E"), c("#9E000000"), c("#03080B"), c("#388897"), c("#89E2EC"), c("#142F36"),
            c("#0B141C"), c("#13232F"), c("#2922D3EE"), c("#06B6D4"), c("#3306B6D4"), c("#67E8F9"),
            c("#6BA5F3FC"), c("#172A38"), true),
        // 8. Lavender Frost
        new TypewriterTheme("lavender", "Lavender Frost", "Lavender", "Soft lilac",
            c("#EEEBF6"), c("#D5CDE5"), c("#F2EFFA"), c("#1F4A3A72"), c("#2E2444"), c("#655980"),
            c("#FBF9FF"), c("#C4BBD4"), c("#685F7C"), c("#FFFFFF"), c("#E6DFF2"), c("#4258487A"), c("#2C2042"),
            c("#E85AA8"), c("#BE297B"), c("#8F185A"), c("#260618"),
            c("#DFD8EB"), c("#8E83A3"), c("#4C435C"), c("#38382A56"), c("#2A213B"), c("#C7BDD8"), c("#E7E0F2"), c("#4D435F"),
            c("#EAE5F3"), c("#FCFBFF"), c("#1F4A3A72"), c("#7C3AED"), c("#1F7C3AED"), c("#6D28D9"),
            c("#612E2444"), c("#FCFBFF"), false),
        // 9. Terracotta Clay
        new TypewriterTheme("terracotta", "Terracotta Clay", "Terracotta", "Warm copper",
            c("#E9D9CD"), c("#CFB4A0"), c("#EFE2D7"), c("#245C301E"), c("#381E12"), c("#725040"),
            c("#F6D8C5"), c("#BF8365"), c("#663822"), c("#FFF8F3"), c("#E7D3C5"), c("#4D6E3E28"), c("#341A0F"),
            c("#D94A36"), c("#AB291A"), c("#7D190E"), c("#210704"),
            c("#E2C0AB"), c("#8E6854"), c("#4A3124"), c("#42442010"), c("#2F1A10"), c("#C99D83"), c("#E7C9B6"), c("#4D3225"),
            c("#E7D5C8"), c("#FCF7F3"), c("#245C301E"), c("#C2410C"), c("#21C2410C"), c("#9A3412"),
            c("#6B381E12"), c("#FFF8F3"), false),
        // 10. Forest Emerald
        new TypewriterTheme("emerald", "Forest Emerald", "Emerald", "Heritage green",
            c("#132C22"), c("#091711"), c("#11281F"), c("#2ED4B872"), c("#F1EEE2"), c("#93B4A4"),
            c("#F2E2B4"), c("#BFA263"), c("#594720"), c("#214536"), c("#0F231B"), c("#40DCC486"), c("#F7F3E6"),
            c("#F2683D"), c("#CF3B1C"), c("#98210C"), c("#220803"),
            c("#E0CC98"), c("#7D704A"), c("#2C2617"), c("#8C000000"), c("#040D09"), c("#9B8858"), c("#E4D19E"), c("#30291A"),
            c("#0E221A"), c("#163327"), c("#29D4B872"), c("#10B981"), c("#3310B981"), c("#6EE7B7"),
            c("#6BF1EEE2"), c("#1C3F30"), true),
        // 11. Sakura Pearl
        new TypewriterTheme("sakura", "Sakura Pearl", "Sakura", "Cherry blossom",
            c("#FCEBF0"), c("#F5D0DC"), c("#FFF4F7"), c("#1F9E3C5C"), c("#4A1D2C"), c("#8F5569"),
            c("#FFFFFF"), c("#E7BAC8"), c("#A6697D"), c("#FFF8FA"), c("#FADCE6"), c("#409E3C5C"), c("#451828"),
            c("#FF5E8E"), c("#E11D5F"), c("#A81245"), c("#FFF5F8"),
            c("#F3D7E0"), c("#B88999"), c("#6C4452"), c("#389E3C5C"), c("#4A2130"), c("#EFCAD6"), c("#F8DFE7"), c("#6D4654"),
            c("#FCE9EF"), c("#FFFAFC"), c("#1F9E3C5C"), c("#DB2777"), c("#24DB2777"), c("#BE185D"),
            c("#614A1D2C"), c("#FFFAFC"), false),
        // 12. Sunset Amber
        new TypewriterTheme("sunset", "Sunset Amber", "Sunset", "Warm coral",
            c("#FCE3CF"), c("#F1BE9E"), c("#FFF0E3"), c("#248C3C1A"), c("#401B0B"), c("#804E36"),
            c("#FFE7D0"), c("#D9946A"), c("#8A4E2A"), c("#FFF7F0"), c("#F6D4BB"), c("#4D8C3C1A"), c("#3D1809"),
            c("#FF5F40"), c("#EA3A1E"), c("#B0220D"), c("#FFF5F0"),
            c("#F2C9A8"), c("#A87350"), c("#5B3820"), c("#3B7A2C10"), c("#3D1E0E"), c("#E8B794"), c("#F4CFAF"), c("#5F3B22"),
            c("#FAE3D0"), c("#FFF9F4"), c("#248C3C1A"), c("#EA580C"), c("#24EA580C"), c("#C2410C"),
            c("#66401B0B"), c("#FFF9F4"), false),
        // 13. Arctic Ice
        new TypewriterTheme("arctic", "Arctic Ice", "Arctic", "Glacier blue",
            c("#E8F2F8"), c("#CEE2EE"), c("#F2F8FC"), c("#1F1E4E6E"), c("#122B3B"), c("#4D6E82"),
            c("#FFFFFF"), c("#A4C2D4"), c("#56768A"), c("#FAFDFF"), c("#DAEBF5"), c("#471E4E6E"), c("#0F2A3A"),
            c("#38BDF8"), c("#0284C7"), c("#0369A1"), c("#F0F9FF"),
            c("#D4E7F2"), c("#7C9FB5"), c("#3B596B"), c("#38122B3B"), c("#1B3647"), c("#BDD7E7"), c("#E1F0F8"), c("#3D5B6D"),
            c("#E5F0F7"), c("#F8FCFF"), c("#1F1E4E6E"), c("#0284C7"), c("#220284C7"), c("#0369A1"),
            c("#61122B3B"), c("#F8FCFF"), false),
        // 14. Steampunk Bronze
        new TypewriterTheme("steampunk", "Steampunk Bronze", "Steampunk", "Aged copper",
            c("#2A1F18"), c("#1A120E"), c("#241913"), c("#2EE0A96D"), c("#F5E3C8"), c("#B39268"),
            c("#F2C98A"), c("#9E6E38"), c("#4D3214"), c("#3C2B20"), c("#1E1510"), c("#40D4A262"), c("#FAF0DF"),
            c("#34D399"), c("#0F766E"), c("#115E59"), c("#F0FDFA"),
            c("#DCA96E"), c("#805930"), c("#301F0F"), c("#99000000"), c("#0C0805"), c("#A67A47"), c("#E3B47C"), c("#3B2714"),
            c("#211812"), c("#2E2119"), c("#2ED4A262"), c("#D97706"), c("#33D97706"), c("#FBBF24"),
            c("#6BF5E3C8"), c("#38281E"), true),
        // 15. Espresso Roast
        new TypewriterTheme("espresso", "Espresso Roast", "Espresso", "Dark coffee",
            c("#261B16"), c("#18100C"), c("#211712"), c("#26C8A989"), c("#F5EBE0"), c("#AA9484"),
            c("#E8CEAD"), c("#997B5A"), c("#473422"), c("#3B2B23"), c("#1E1511"), c("#38E3C6A2"), c("#F8EFE4"),
            c("#F97316"), c("#C2410C"), c("#9A3412"), c("#FFF7ED"),
            c("#D4B898"), c("#7B624B"), c("#2D2118"), c("#99000000"), c("#0E0907"), c("#9B7F62"), c("#D8BF9F"), c("#33261C"),
            c("#1E1511"), c("#2C1F19"), c("#26C8A989"), c("#C27803"), c("#33F59E0B"), c("#FCD34D"),
            c("#6BF5EBE0"), c("#36261E"), true),
        // 16. Mint Cream
        new TypewriterTheme("mint", "Mint Cream", "Mint", "Fresh pastel",
            c("#E2F5EE"), c("#C4E6D9"), c("#EFFAF6"), c("#1F134E3C"), c("#113327"), c("#4B7364"),
            c("#FFFFFF"), c("#96BEB0"), c("#4E7868"), c("#FAFFFD"), c("#D8EFE6"), c("#42134E3C"), c("#0F3024"),
            c("#FB7185"), c("#E11D48"), c("#9F1239"), c("#FFF1F2"),
            c("#CBE5DA"), c("#7BA495"), c("#385B4E"), c("#36113327"), c("#1A3B2F"), c("#B3D9CB"), c("#DDF2EA"), c("#3A5F52"),
            c("#E0F3EB"), c("#F7FCFA"), c("#1F134E3C"), c("#059669"), c("#21059669"), c("#047857"),
            c("#61113327"), c("#F7FCFA"), false),
        // 17. Burgundy Velvet
        new TypewriterTheme("burgundy", "Burgundy Velvet", "Burgundy", "Wine & gold",
            c("#34131E"), c("#1E0A11"), c("#2C101A"), c("#2EE3C582"), c("#F7EBF0"), c("#BA8C9E"),
            c("#F3D999"), c("#A68440"), c("#544018"), c("#4A1C2B"), c("#250C15"), c("#40E3C582"), c("#FDF2F6"),
            c("#FB7185"), c("#BE123C"), c("#881337"), c("#FFF1F2"),
            c("#DFC27B"), c("#806936"), c("#302612"), c("#99000000"), c("#110509"), c("#A6894A"), c("#E6CA86"), c("#382C15"),
            c("#240C14"), c("#361420"), c("#2EE3C582"), c("#E11D48"), c("#33E11D48"), c("#FDA4AF"),
            c("#6BF7EBF0"), c("#421927"), true),
        // 18. Graphite Lime
        new TypewriterTheme("lime", "Graphite Lime", "Lime", "Matte & neon",
            c("#1C2023"), c("#121517"), c("#191D20"), c("#2684CC16"), c("#ECFCCB"), c("#96A888"),
            c("#9CA3AF"), c("#4B5563"), c("#1F2937"), c("#2E3439"), c("#191C20"), c("#33A3E635"), c("#F4FCE3"),
            c("#A3E635"), c("#65A30D"), c("#3F6212"), c("#1A2E05"),
            c("#849282"), c("#434E42"), c("#191F18"), c("#99000000"), c("#0B0D0E"), c("#5A6857"), c("#96A894"), c("#222A21"),
            c("#161A1C"), c("#23282C"), c("#26A3E635"), c("#65A30D"), c("#3384CC16"), c("#BEF264"),
            c("#6BECFCCB"), c("#2A3035"), true),
        // 19. Oceanic Teal
        new TypewriterTheme("ocean", "Oceanic Teal", "Ocean", "Deep Pacific",
            c("#0F2D33"), c("#081C20"), c("#0C262C"), c("#2E2DD4BF"), c("#E6FFFA"), c("#7EBAB2"),
            c("#CCFBF1"), c("#3F8E85"), c("#184540"), c("#194048"), c("#0B2126"), c("#405EEAD4"), c("#F0FDFA"),
            c("#FB923C"), c("#EA580C"), c("#9A3412"), c("#FFF7ED"),
            c("#86D1C8"), c("#35736C"), c("#112E2B"), c("#99000000"), c("#041012"), c("#449990"), c("#99DDD5"), c("#153835"),
            c("#0A2024"), c("#133238"), c("#2E2DD4BF"), c("#14B8A6"), c("#3314B8A6"), c("#5EEAD4"),
            c("#6BE6FFFA"), c("#163940"), true),
        // 20. Champagne Silk
        new TypewriterTheme("champagne", "Champagne Silk", "Champagne", "Luxury pearl",
            c("#F5EFE6"), c("#E6DAC9"), c("#FAF5EE"), c("#248C7245"), c("#332919"), c("#7A684D"),
            c("#FFF6DF"), c("#C9B080"), c("#7D6538"), c("#FFFCF7"), c("#ECE1D2"), c("#4D8C7245"), c("#2E2415"),
            c("#F43F5E"), c("#BE123C"), c("#881337"), c("#FFF1F2"),
            c("#E6D4B3"), c("#9C855A"), c("#4F4128"), c("#3B47361C"), c("#2B2112"), c("#CFB992"), c("#ECDBBC"), c("#524328"),
            c("#F2EAE0"), c("#FFFCF8"), c("#248C7245"), c("#A16207"), c("#22A16207"), c("#854D0E"),
            c("#66332919"), c("#FFFCF8"), false),
        // 21. Solarized Cream
        new TypewriterTheme("solarized", "Solarized Cream", "Solarized", "Warm study",
            c("#FDF6E3"), c("#EEE8D5"), c("#F8F1DC"), c("#26586E75"), c("#073642"), c("#586E75"),
            c("#FFFBF0"), c("#D3CBB3"), c("#839496"), c("#FFFDF6"), c("#EFE8D4"), c("#4A586E75"), c("#073642"),
            c("#EE6A5E"), c("#DC322F"), c("#A11F1C"), c("#FFF5F5"),
            c("#E4DCC4"), c("#93A1A1"), c("#586E75"), c("#3B073642"), c("#073642"), c("#D3CBB3"), c("#EEE8D5"), c("#586E75"),
            c("#F5EEDB"), c("#FFFDF6"), c("#26586E75"), c("#268BD2"), c("#22268BD2"), c("#1D6FA5"),
            c("#66073642"), c("#FFFDF6"), false),
        // 22. Matcha Dark
        new TypewriterTheme("matchadark", "Matcha Dark", "Matcha Dk", "Zen forest",
            c("#1A231E"), c("#101713"), c("#17201B"), c("#26A3C9A8"), c("#E6F2EB"), c("#8EAA99"),
            c("#B4D4BC"), c("#5C8068"), c("#263A2E"), c("#28382F"), c("#16211B"), c("#3AA3C9A8"), c("#F0FAF3"),
            c("#F59E0B"), c("#D97706"), c("#92400E"), c("#241203"),
            c("#A3C4AC"), c("#4D6E59"), c("#1F2F25"), c("#99000000"), c("#0B110E"), c("#5D8069"), c("#B8D9C1"), c("#283A2F"),
            c("#141C18"), c("#1F2B24"), c("#26A3C9A8"), c("#4ADE80"), c("#2E4ADE80"), c("#86EFAC"),
            c("#6BE6F2EB"), c("#24332A"), true),
        // 23. Retro Gameboy
        new TypewriterTheme("gameboy", "Retro Handheld", "Retro GB", "Classic olive",
            c("#D7D9CE"), c("#B8BCAC"), c("#E2E4DA"), c("#28303B24"), c("#232C1C"), c("#57624C"),
            c("#EEF0E6"), c("#A6AB98"), c("#5F6752"), c("#F3F5EC"), c("#D6DBC9"), c("#4D303B24"), c("#1E2817"),
            c("#B93A73"), c("#962357"), c("#6D153D"), c("#FDF2F8"),
            c("#C5CAB8"), c("#7B836E"), c("#3D4533"), c("#3B1E2817"), c("#1E2817"), c("#AEB4A0"), c("#DCE0D0"), c("#47513B"),
            c("#CFD3C5"), c("#F1F3EA"), c("#28303B24"), c("#4A3A9C"), c("#224A3A9C"), c("#3A2C7D"),
            c("#66232C1C"), c("#F1F3EA"), false),
        // 24. Amber Terminal
        new TypewriterTheme("terminal", "Amber CRT", "CRT Amber", "Retro hacker",
            c("#16130E"), c("#0B0906"), c("#13100B"), c("#2EF59E0B"), c("#FDE68A"), c("#B48940"),
            c("#FCD34D"), c("#B45309"), c("#451A03"), c("#241E14"), c("#120E09"), c("#40F59E0B"), c("#FDE68A"),
            c("#FB7185"), c("#E11D48"), c("#881337"), c("#FFF1F2"),
            c("#D99B38"), c("#784812"), c("#2A1905"), c("#99000000"), c("#050402"), c("#925E18"), c("#FBBF24"), c("#3B2406"),
            c("#120F0A"), c("#1D1810"), c("#2EF59E0B"), c("#F59E0B"), c("#33F59E0B"), c("#FCD34D"),
            c("#6BFDE68A"), c("#211B12"), true),
        // 25. Nordic Slate
        new TypewriterTheme("nord", "Nordic Slate", "Nord", "Frost blue",
            c("#2E3440"), c("#232831"), c("#2B303B"), c("#2688C0D0"), c("#ECEFF4"), c("#9AA6BA"),
            c("#81A1C1"), c("#4C566A"), c("#2E3440"), c("#3B4252"), c("#2B303B"), c("#3388C0D0"), c("#ECEFF4"),
            c("#D08770"), c("#BF616A"), c("#8E3E46"), c("#FFF5F5"),
            c("#8896AE"), c("#4C566A"), c("#262B35"), c("#99000000"), c("#1C2027"), c("#5E6B82"), c("#A4B1C6"), c("#323845"),
            c("#262B34"), c("#343B48"), c("#2688C0D0"), c("#88C0D0"), c("#3388C0D0"), c("#88C0D0"),
            c("#6BECEFF4"), c("#38404F"), true),
        // 26. Royal Purple
        new TypewriterTheme("royal", "Royal Amethyst", "Amethyst", "Velvet plum",
            c("#231633"), c("#140B20"), c("#1E122C"), c("#2EC084FC"), c("#F5EDFF"), c("#AE94C9"),
            c("#E9D5FF"), c("#8B5CF6"), c("#3B1B66"), c("#33214A"), c("#1C102B"), c("#3DC084FC"), c("#FAF5FF"),
            c("#F472B6"), c("#DB2777"), c("#9D174D"), c("#FDF2F8"),
            c("#C4B5FD"), c("#6D4B94"), c("#2E1D45"), c("#99000000"), c("#0D0614"), c("#8063A8"), c("#D8B4FE"), c("#362252"),
            c("#1A1026"), c("#2A1B3D"), c("#2EC084FC"), c("#A855F7"), c("#33A855F7"), c("#D8B4FE"),
            c("#6BF5EDFF"), c("#2F1F44"), true),

        // ── Cinematic Dark Pack (27 unofficial fan-inspired original palettes) ──
        // 27. Arc Armor (bg #261416, key #A83225, accent #DDAA45)
        new TypewriterTheme("arc_armor", "Arc Armor", "Arc", "Crimson & gold ★",
            c("#261416"), c("#190D0F"), c("#211113"), c("#2EDDAA45"), c("#F5F7FA"), c("#AFAAAC"),
            c("#EBCE93"), c("#DDAA45"), c("#6A5221"), c("#A83225"), c("#79241B"), c("#42DDAA45"), c("#F5F7FA"),
            c("#E4BD6E"), c("#DDAA45"), c("#96742F"), c("#0B0D10"),
            c("#E7C47D"), c("#73532A"), c("#1C0F10"), c("#96000000"), c("#11090A"), c("#9D7635"), c("#E9C988"), c("#221214"),
            c("#1F1012"), c("#372729"), c("#29DDAA45"), c("#DDAA45"), c("#33DDAA45"), c("#E8C581"),
            c("#6BF5F7FA"), c("#8B2B22"), true),
        // 28. Star Shield (bg #101F38, key #244E82, accent #C9A65A)
        new TypewriterTheme("star_shield", "Star Shield", "Shield", "Tactical navy",
            c("#101F38"), c("#0B1425"), c("#0E1B30"), c("#2EC9A65A"), c("#F5F7FA"), c("#A7AEB8"),
            c("#E0CB9F"), c("#C9A65A"), c("#60502B"), c("#244E82"), c("#1A385E"), c("#42C9A65A"), c("#F5F7FA"),
            c("#D5BA7E"), c("#C9A65A"), c("#89713D"), c("#0B0D10"),
            c("#D9C18C"), c("#5E5846"), c("#0C172A"), c("#96000000"), c("#070E19"), c("#88774E"), c("#DCC695"), c("#0E1C32"),
            c("#0D192E"), c("#233148"), c("#29C9A65A"), c("#C9A65A"), c("#33C9A65A"), c("#DAC28F"),
            c("#6BF5F7FA"), c("#204472"), true),
        // 29. Gamma Titan (bg #142419, key #315E37, accent #A5D65B)
        new TypewriterTheme("gamma_titan", "Gamma Titan", "Gamma", "Lab emerald",
            c("#142419"), c("#0D1810"), c("#111F16"), c("#2EA5D65B"), c("#F5F7FA"), c("#A8AFAE"),
            c("#CBE7A0"), c("#A5D65B"), c("#4F672C"), c("#315E37"), c("#234428"), c("#42A5D65B"), c("#F5F7FA"),
            c("#B9DF7F"), c("#A5D65B"), c("#70923E"), c("#0B0D10"),
            c("#C0E28C"), c("#516F35"), c("#0F1B13"), c("#96000000"), c("#09100B"), c("#729844"), c("#C5E596"), c("#122016"),
            c("#101E14"), c("#27362B"), c("#29A5D65B"), c("#A5D65B"), c("#33A5D65B"), c("#C2E38F"),
            c("#6BF5F7FA"), c("#2B5130"), true),
        // 30. Storm Hammer (bg #171C2C, key #354C6B, accent #C6A46A)
        new TypewriterTheme("storm_hammer", "Storm Hammer", "Storm", "Ashen steel",
            c("#171C2C"), c("#0F121D"), c("#141826"), c("#2EC6A46A"), c("#F5F7FA"), c("#AAADB4"),
            c("#DECAA9"), c("#C6A46A"), c("#5F4F33"), c("#354C6B"), c("#26374D"), c("#42C6A46A"), c("#F5F7FA"),
            c("#D3B88B"), c("#C6A46A"), c("#877048"), c("#0B0D10"),
            c("#D7BF97"), c("#605546"), c("#111521"), c("#96000000"), c("#0A0D14"), c("#897454"), c("#DBC5A0"), c("#151928"),
            c("#131724"), c("#2A2E3D"), c("#29C6A46A"), c("#C6A46A"), c("#33C6A46A"), c("#D8C19A"),
            c("#6BF5F7FA"), c("#2E415D"), true),
        // 31. Red Ledger (bg #21151A, key #51252D, accent #D64B43)
        new TypewriterTheme("red_ledger", "Red Ledger", "Ledger", "Shadow crimson",
            c("#21151A"), c("#160E11"), c("#1C1216"), c("#2ED64B43"), c("#F5F7FA"), c("#ADAAAE"),
            c("#E79792"), c("#D64B43"), c("#672420"), c("#51252D"), c("#3A1B20"), c("#42D64B43"), c("#F5F7FA"),
            c("#DF736C"), c("#D64B43"), c("#92332E"), c("#0B0D10"),
            c("#E2817B"), c("#6D2C2B"), c("#191014"), c("#96000000"), c("#0F090C"), c("#973835"), c("#E58C87"), c("#1E1317"),
            c("#1B1115"), c("#33282C"), c("#29D64B43"), c("#D64B43"), c("#33D64B43"), c("#E3857F"),
            c("#6BF5F7FA"), c("#462129"), true),
        // 32. Violet Arrow (bg #19172A, key #38334F, accent #A88BCB)
        new TypewriterTheme("violet_arrow", "Violet Arrow", "Arrow", "Dusk plum",
            c("#19172A"), c("#100F1C"), c("#161424"), c("#2EA88BCB"), c("#F5F7FA"), c("#AAABB3"),
            c("#CDBCE1"), c("#A88BCB"), c("#514361"), c("#38334F"), c("#282539"), c("#42A88BCB"), c("#F5F7FA"),
            c("#BBA5D6"), c("#A88BCB"), c("#725F8A"), c("#0B0D10"),
            c("#C2AEDB"), c("#55486E"), c("#131120"), c("#96000000"), c("#0B0A13"), c("#766293"), c("#C7B5DE"), c("#161526"),
            c("#141322"), c("#2B2A3B"), c("#29A88BCB"), c("#A88BCB"), c("#33A88BCB"), c("#C4B0DC"),
            c("#6BF5F7FA"), c("#312D47"), true),
        // 33. Astral Sanctum (bg #101729, key #34365B, accent #D98A42)
        new TypewriterTheme("astral_sanctum", "Astral Sanctum", "Sanctum", "Mystic amber ★",
            c("#101729"), c("#0B0F1B"), c("#0E1423"), c("#2ED98A42"), c("#F5F7FA"), c("#A7ABB3"),
            c("#E9BB91"), c("#D98A42"), c("#684220"), c("#34365B"), c("#252742"), c("#42D98A42"), c("#F5F7FA"),
            c("#E1A46C"), c("#D98A42"), c("#945E2D"), c("#0B0D10"),
            c("#E4AD7B"), c("#644734"), c("#0C111F"), c("#96000000"), c("#070A12"), c("#936239"), c("#E7B486"), c("#0E1525"),
            c("#0D1322"), c("#232A3A"), c("#29D98A42"), c("#D98A42"), c("#33D98A42"), c("#E5AF7E"),
            c("#6BF5F7FA"), c("#2C2F50"), true),
        // 34. Hex Crimson (bg #171329, key #49213E, accent #E34B70)
        new TypewriterTheme("hex_crimson", "Hex Crimson", "Hex", "Chaos rose ★",
            c("#171329"), c("#0F0D1B"), c("#141023"), c("#2EE34B70"), c("#F5F7FA"), c("#AAA9B3"),
            c("#EF97AC"), c("#E34B70"), c("#6D2436"), c("#49213E"), c("#35182D"), c("#42E34B70"), c("#F5F7FA"),
            c("#E9738F"), c("#E34B70"), c("#9A334C"), c("#0B0D10"),
            c("#EB819B"), c("#6D2B47"), c("#110E1F"), c("#96000000"), c("#0A0912"), c("#9C3757"), c("#ED8CA3"), c("#151125"),
            c("#131022"), c("#2A263A"), c("#29E34B70"), c("#E34B70"), c("#33E34B70"), c("#EC859E"),
            c("#6BF5F7FA"), c("#3E1E39"), true),
        // 35. Starlight Crew (bg #101A2C, key #263D62, accent #D66CA9)
        new TypewriterTheme("starlight_crew", "Starlight Crew", "Starlight", "Cosmic cobalt",
            c("#101A2C"), c("#0B111D"), c("#0E1626"), c("#2ED66CA9"), c("#F5F7FA"), c("#A7ACB4"),
            c("#E7AACD"), c("#D66CA9"), c("#673451"), c("#263D62"), c("#1B2C47"), c("#42D66CA9"), c("#F5F7FA"),
            c("#DF8CBC"), c("#D66CA9"), c("#924973"), c("#0B0D10"),
            c("#E298C3"), c("#633C60"), c("#0C1421"), c("#96000000"), c("#070C14"), c("#914F7D"), c("#E5A1C8"), c("#0E1728"),
            c("#0D1524"), c("#232C3D"), c("#29D66CA9"), c("#D66CA9"), c("#33D66CA9"), c("#E39BC5"),
            c("#6BF5F7FA"), c("#213556"), true),
        // 36. Infinity Titan (bg #151329, key #3A285B, accent #B18CEB)
        new TypewriterTheme("infinity_titan", "Infinity Titan", "Titan", "Obsidian violet",
            c("#151329"), c("#0E0D1B"), c("#121023"), c("#2EB18CEB"), c("#F5F7FA"), c("#A9A9B3"),
            c("#D2BCF3"), c("#B18CEB"), c("#554371"), c("#3A285B"), c("#2A1D42"), c("#42B18CEB"), c("#F5F7FA"),
            c("#C2A5EF"), c("#B18CEB"), c("#785FA0"), c("#0B0D10"),
            c("#C8AEF1"), c("#57467A"), c("#100E1F"), c("#96000000"), c("#090912"), c("#7A62A7"), c("#CDB5F2"), c("#131125"),
            c("#111022"), c("#28263A"), c("#29B18CEB"), c("#B18CEB"), c("#33B18CEB"), c("#CAB1F1"),
            c("#6BF5F7FA"), c("#322350"), true),
        // 37. Photon Star (bg #111D30, key #244C78, accent #E1B64E)
        new TypewriterTheme("photon_star", "Photon Star", "Photon", "Starfire blue",
            c("#111D30"), c("#0B1320"), c("#0F1929"), c("#2EE1B64E"), c("#F5F7FA"), c("#A7ADB5"),
            c("#EED598"), c("#E1B64E"), c("#6C5725"), c("#244C78"), c("#1A3756"), c("#42E1B64E"), c("#F5F7FA"),
            c("#E8C675"), c("#E1B64E"), c("#997C35"), c("#0B0D10"),
            c("#EACC83"), c("#685D3D"), c("#0D1624"), c("#96000000"), c("#080D16"), c("#988044"), c("#ECD08E"), c("#0F1A2B"),
            c("#0E1827"), c("#242F41"), c("#29E1B64E"), c("#E1B64E"), c("#33E1B64E"), c("#EBCD87"),
            c("#6BF5F7FA"), c("#204268"), true),
        // 38. Emerald Trickster (bg #171A25, key #344C36, accent #C5A34A)
        new TypewriterTheme("emerald_trickster", "Emerald Trickster", "Trickster", "Gilded jade ★",
            c("#171A25"), c("#0F1118"), c("#141620"), c("#2EC5A34A"), c("#F5F7FA"), c("#AAACB2"),
            c("#DDCA96"), c("#C5A34A"), c("#5F4E24"), c("#344C36"), c("#253727"), c("#42C5A34A"), c("#F5F7FA"),
            c("#D2B772"), c("#C5A34A"), c("#866F32"), c("#0B0D10"),
            c("#D6BF80"), c("#605435"), c("#11141C"), c("#96000000"), c("#0A0C11"), c("#88733D"), c("#DAC48B"), c("#151721"),
            c("#13151E"), c("#2A2C36"), c("#29C5A34A"), c("#C5A34A"), c("#33C5A34A"), c("#D8C084"),
            c("#6BF5F7FA"), c("#2E4132"), true),
        // 39. Vibranium Night (bg #10131E, key #29243D, accent #A77AE8)
        new TypewriterTheme("vibranium_night", "Vibranium Night", "Vibranium", "Kinetic violet ★",
            c("#10131E"), c("#0B0D14"), c("#0E101A"), c("#2EA77AE8"), c("#F5F7FA"), c("#A7A9AF"),
            c("#CCB2F2"), c("#A77AE8"), c("#503B6F"), c("#29243D"), c("#1E1A2C"), c("#42A77AE8"), c("#F5F7FA"),
            c("#BA97ED"), c("#A77AE8"), c("#72539E"), c("#0B0D10"),
            c("#C1A2EF"), c("#4F3E73"), c("#0C0E16"), c("#96000000"), c("#07090E"), c("#7256A1"), c("#C7AAF0"), c("#0E111B"),
            c("#0D1019"), c("#232630"), c("#29A77AE8"), c("#A77AE8"), c("#33A77AE8"), c("#C3A5EF"),
            c("#6BF5F7FA"), c("#242036"), true),
        // 40. Royal Wave (bg #101C27, key #254B5C, accent #65D8E4)
        new TypewriterTheme("royal_wave", "Royal Wave", "Wave", "Tech cyan",
            c("#101C27"), c("#0B121A"), c("#0E1822"), c("#2E65D8E4"), c("#F5F7FA"), c("#A7ADB2"),
            c("#A6E8EF"), c("#65D8E4"), c("#30686D"), c("#254B5C"), c("#1B3642"), c("#4265D8E4"), c("#F5F7FA"),
            c("#87E1EA"), c("#65D8E4"), c("#45939B"), c("#0B0D10"),
            c("#93E4EC"), c("#346B76"), c("#0C151D"), c("#96000000"), c("#070D12"), c("#4796A2"), c("#9CE6EE"), c("#0E1923"),
            c("#0D1720"), c("#232E38"), c("#2965D8E4"), c("#65D8E4"), c("#3365D8E4"), c("#96E4ED"),
            c("#6BF5F7FA"), c("#204150"), true),
        // 41. Steel Alloy (bg #171B20, key #373E46, accent #A9B6C2)
        new TypewriterTheme("steel_alloy", "Steel Alloy", "Alloy", "Gunmetal slate",
            c("#171B20"), c("#0F1215"), c("#14171C"), c("#2EA9B6C2"), c("#F5F7FA"), c("#AAACB0"),
            c("#CDD5DC"), c("#A9B6C2"), c("#51575D"), c("#373E46"), c("#282D32"), c("#42A9B6C2"), c("#F5F7FA"),
            c("#BCC6CF"), c("#A9B6C2"), c("#737C84"), c("#0B0D10"),
            c("#C3CCD4"), c("#545C64"), c("#111418"), c("#96000000"), c("#0A0C0E"), c("#768089"), c("#C8D0D8"), c("#15181D"),
            c("#13161A"), c("#2A2D32"), c("#29A9B6C2"), c("#A9B6C2"), c("#33A9B6C2"), c("#C5CDD6"),
            c("#6BF5F7FA"), c("#30363E"), true),
        // 42. Synthezoid (bg #151A29, key #483342, accent #A6C87C)
        new TypewriterTheme("synthezoid", "Synthezoid", "Synth", "Plum & sage",
            c("#151A29"), c("#0E111B"), c("#121623"), c("#2EA6C87C"), c("#F5F7FA"), c("#A9ACB3"),
            c("#CBDFB3"), c("#A6C87C"), c("#50603C"), c("#483342"), c("#342530"), c("#42A6C87C"), c("#F5F7FA"),
            c("#BAD499"), c("#A6C87C"), c("#718854"), c("#0B0D10"),
            c("#C1D8A3"), c("#52634C"), c("#10141F"), c("#96000000"), c("#090C12"), c("#738B5F"), c("#C6DCAB"), c("#131725"),
            c("#111522"), c("#282C3A"), c("#29A6C87C"), c("#A6C87C"), c("#33A6C87C"), c("#C2DAA6"),
            c("#6BF5F7FA"), c("#3D2E3C"), true),
        // 43. Web Crimson (bg #171421, key #51222C, accent #367FC0)
        new TypewriterTheme("web_crimson", "Web Crimson", "Web", "Crimson & blue",
            c("#171421"), c("#0F0D16"), c("#14111C"), c("#2E367FC0"), c("#F5F7FA"), c("#AAAAB0"),
            c("#8AB5DA"), c("#367FC0"), c("#1A3D5C"), c("#51222C"), c("#3A1820"), c("#42367FC0"), c("#F5F7FA"),
            c("#629BCE"), c("#367FC0"), c("#255683"), c("#0B0D10"),
            c("#72A5D3"), c("#244164"), c("#110F19"), c("#96000000"), c("#0A090F"), c("#2B5A88"), c("#7EADD7"), c("#15121E"),
            c("#13101B"), c("#2A2733"), c("#29367FC0"), c("#367FC0"), c("#33367FC0"), c("#76A8D4"),
            c("#6BF5F7FA"), c("#441F2A"), true),
        // 44. Nano Spider (bg #101820, key #71352A, accent #D6A64C)
        new TypewriterTheme("nano_spider", "Nano Spider", "Nano", "Armored gold",
            c("#101820"), c("#0B1015"), c("#0E151C"), c("#2ED6A64C"), c("#F5F7FA"), c("#A7ABB0"),
            c("#E7CB97"), c("#D6A64C"), c("#675024"), c("#71352A"), c("#51261E"), c("#42D6A64C"), c("#F5F7FA"),
            c("#DFBA73"), c("#D6A64C"), c("#927134"), c("#0B0D10"),
            c("#E2C182"), c("#635432"), c("#0C1218"), c("#96000000"), c("#070B0E"), c("#91743D"), c("#E5C68C"), c("#0E161D"),
            c("#0D141A"), c("#232A32"), c("#29D6A64C"), c("#D6A64C"), c("#33D6A64C"), c("#E3C285"),
            c("#6BF5F7FA"), c("#5C2F28"), true),
        // 45. Symbiote (bg #17131E, key #302A36, accent #A9C7C5)
        new TypewriterTheme("symbiote", "Symbiote", "Symbiote", "Pitch slate",
            c("#17131E"), c("#0F0D14"), c("#14101A"), c("#2EA9C7C5"), c("#F5F7FA"), c("#AAA9AF"),
            c("#CDDFDD"), c("#A9C7C5"), c("#51605F"), c("#302A36"), c("#231E27"), c("#42A9C7C5"), c("#F5F7FA"),
            c("#BCD3D2"), c("#A9C7C5"), c("#738786"), c("#0B0D10"),
            c("#C3D8D6"), c("#545F64"), c("#110E16"), c("#96000000"), c("#0A090E"), c("#76888B"), c("#C8DBDA"), c("#15111B"),
            c("#131019"), c("#2A2630"), c("#29A9C7C5"), c("#A9C7C5"), c("#33A9C7C5"), c("#C5D9D8"),
            c("#6BF5F7FA"), c("#2A2531"), true),
        // 46. Lunar Knight (bg #171323, key #393447, accent #D1C6A9)
        new TypewriterTheme("lunar_knight", "Lunar Knight", "Lunar", "Silver bone",
            c("#171323"), c("#0F0D17"), c("#14101E"), c("#2ED1C6A9"), c("#F5F7FA"), c("#AAA9B1"),
            c("#E4DECD"), c("#D1C6A9"), c("#645F51"), c("#393447"), c("#292533"), c("#42D1C6A9"), c("#F5F7FA"),
            c("#DBD3BC"), c("#D1C6A9"), c("#8E8773"), c("#0B0D10"),
            c("#DFD7C3"), c("#655E5B"), c("#110E1A"), c("#96000000"), c("#0A0910"), c("#90877A"), c("#E2DBC8"), c("#151120"),
            c("#13101D"), c("#2A2635"), c("#29D1C6A9"), c("#D1C6A9"), c("#33D1C6A9"), c("#E0D8C5"),
            c("#6BF5F7FA"), c("#322D3F"), true),
        // 47. Mercenary (bg #171A27, key #66242D, accent #E3B94D)
        new TypewriterTheme("mercenary", "Mercenary", "Merc", "Scarlet & gold",
            c("#171A27"), c("#0F111A"), c("#141622"), c("#2EE3B94D"), c("#F5F7FA"), c("#AAACB2"),
            c("#EFD698"), c("#E3B94D"), c("#6D5925"), c("#66242D"), c("#491A20"), c("#42E3B94D"), c("#F5F7FA"),
            c("#E9C874"), c("#E3B94D"), c("#9A7E34"), c("#0B0D10"),
            c("#EBCE82"), c("#6D5D37"), c("#11141D"), c("#96000000"), c("#0A0C12"), c("#9C8140"), c("#EDD28D"), c("#151723"),
            c("#131520"), c("#2A2C38"), c("#29E3B94D"), c("#E3B94D"), c("#33E3B94D"), c("#ECCF86"),
            c("#6BF5F7FA"), c("#55222C"), true),
        // 48. Photon Trio (bg #121B2C, key #49365D, accent #E58CBB)
        new TypewriterTheme("photon_trio", "Photon Trio", "Trio", "Nebula plum",
            c("#121B2C"), c("#0C121D"), c("#0F1726"), c("#2EE58CBB"), c("#F5F7FA"), c("#A8ACB4"),
            c("#F0BCD8"), c("#E58CBB"), c("#6E435A"), c("#49365D"), c("#352743"), c("#42E58CBB"), c("#F5F7FA"),
            c("#EBA5CA"), c("#E58CBB"), c("#9C5F7F"), c("#0B0D10"),
            c("#EDAECF"), c("#6B4A68"), c("#0E1421"), c("#96000000"), c("#080C14"), c("#9B6489"), c("#EEB5D3"), c("#101828"),
            c("#0F1624"), c("#252D3D"), c("#29E58CBB"), c("#E58CBB"), c("#33E58CBB"), c("#EDB1D1"),
            c("#6BF5F7FA"), c("#3D3052"), true),
        // 49. Cosmic Four (bg #101D29, key #284B6D, accent #62C8EA)
        new TypewriterTheme("cosmic_four", "Cosmic Four", "Four", "Quantum blue ★",
            c("#101D29"), c("#0B131B"), c("#0E1923"), c("#2E62C8EA"), c("#F5F7FA"), c("#A7ADB3"),
            c("#A4DFF3"), c("#62C8EA"), c("#2F6070"), c("#284B6D"), c("#1D364E"), c("#4262C8EA"), c("#F5F7FA"),
            c("#85D4EF"), c("#62C8EA"), c("#43889F"), c("#0B0D10"),
            c("#91D8F0"), c("#32657A"), c("#0C161F"), c("#96000000"), c("#070D12"), c("#458CA6"), c("#9BDCF2"), c("#0E1A25"),
            c("#0D1822"), c("#232F3A"), c("#2962C8EA"), c("#62C8EA"), c("#3362C8EA"), c("#94DAF1"),
            c("#6BF5F7FA"), c("#23415E"), true),
        // 50. Assembly (bg #14172A, key #293C5A, accent #C99D50)
        new TypewriterTheme("assembly", "Assembly", "Assembly", "Classic blue",
            c("#14172A"), c("#0D0F1C"), c("#111424"), c("#2EC99D50"), c("#F5F7FA"), c("#A8ABB3"),
            c("#E0C69A"), c("#C99D50"), c("#604B26"), c("#293C5A"), c("#1E2B41"), c("#42C99D50"), c("#F5F7FA"),
            c("#D5B376"), c("#C99D50"), c("#896B36"), c("#0B0D10"),
            c("#D9BA84"), c("#604F3A"), c("#0F1120"), c("#96000000"), c("#090A13"), c("#8A6E43"), c("#DCC08F"), c("#121526"),
            c("#101322"), c("#272A3B"), c("#29C99D50"), c("#C99D50"), c("#33C99D50"), c("#DABC88"),
            c("#6BF5F7FA"), c("#24344F"), true),
        // 51. Chrome Age (bg #181326, key #382C4A, accent #D35B4D)
        new TypewriterTheme("chrome_age", "Chrome Age", "Chrome", "Dusk ember",
            c("#181326"), c("#100D19"), c("#151021"), c("#2ED35B4D"), c("#F5F7FA"), c("#AAA9B2"),
            c("#E5A098"), c("#D35B4D"), c("#652C25"), c("#382C4A"), c("#282035"), c("#42D35B4D"), c("#F5F7FA"),
            c("#DD7F74"), c("#D35B4D"), c("#8F3E34"), c("#0B0D10"),
            c("#E08C82"), c("#673136"), c("#120E1C"), c("#96000000"), c("#0B0911"), c("#92423F"), c("#E3968D"), c("#161122"),
            c("#14101F"), c("#2A2637"), c("#29D35B4D"), c("#D35B4D"), c("#33D35B4D"), c("#E18F86"),
            c("#6BF5F7FA"), c("#312642"), true),
        // 52. Snap Dusk (bg #171326, key #3C2859, accent #D49B54)
        new TypewriterTheme("snap_dusk", "Snap Dusk", "Dusk", "Gold & plum",
            c("#171326"), c("#0F0D19"), c("#141021"), c("#2ED49B54"), c("#F5F7FA"), c("#AAA9B2"),
            c("#E6C59C"), c("#D49B54"), c("#664A28"), c("#3C2859"), c("#2B1D40"), c("#42D49B54"), c("#F5F7FA"),
            c("#DDB17A"), c("#D49B54"), c("#906939"), c("#0B0D10"),
            c("#E1B987"), c("#664C39"), c("#110E1C"), c("#96000000"), c("#0A0911"), c("#926B44"), c("#E3BF92"), c("#151122"),
            c("#13101F"), c("#2A2637"), c("#29D49B54"), c("#D49B54"), c("#33D49B54"), c("#E2BB8B"),
            c("#6BF5F7FA"), c("#34234E"), true),
        // 53. Zero Hour (bg #171A25, key #333D4C, accent #B7A5C8)
        new TypewriterTheme("zero_hour", "Zero Hour", "Zero", "Twilight steel",
            c("#171A25"), c("#0F1118"), c("#141620"), c("#2EB7A5C8"), c("#F5F7FA"), c("#AAACB2"),
            c("#D5CBDF"), c("#B7A5C8"), c("#584F60"), c("#333D4C"), c("#252C37"), c("#42B7A5C8"), c("#F5F7FA"),
            c("#C7B9D4"), c("#B7A5C8"), c("#7C7088"), c("#0B0D10"),
            c("#CDC0D8"), c("#5A5469"), c("#11141C"), c("#96000000"), c("#0A0C11"), c("#7F748F"), c("#D1C5DC"), c("#151721"),
            c("#13151E"), c("#2A2C36"), c("#29B7A5C8"), c("#B7A5C8"), c("#33B7A5C8"), c("#CEC2DA"),
            c("#6BF5F7FA"), c("#2D3543"), true)
    );

    public static final List<BackspaceAccent> BS_ACCENTS = Arrays.asList(
        new BackspaceAccent("classic", "Classic Red", c("#FF5A4C"), c("#F03224"), c("#C91C11"), c("#1D0907")),
        new BackspaceAccent("cobalt", "Cobalt Blue", c("#60A5FA"), c("#2563EB"), c("#1D4ED8"), c("#F8FAFC")),
        new BackspaceAccent("emerald", "Emerald", c("#34D399"), c("#059669"), c("#047857"), c("#052E16")),
        new BackspaceAccent("gold", "Amber Gold", c("#FDE047"), c("#D97706"), c("#92400E"), c("#291504")),
        new BackspaceAccent("rose", "Berry Rose", c("#FB7185"), c("#E11D48"), c("#9F1239"), c("#FFF1F2")),
        new BackspaceAccent("noir", "Graphite", c("#475569"), c("#1E293B"), c("#0F172A"), c("#F8FAFC")),
        new BackspaceAccent("coral", "Coral Sunset", c("#FFA07A"), c("#F97316"), c("#C2410C"), c("#FFF7ED")),
        new BackspaceAccent("violet", "Royal Violet", c("#C084FC"), c("#7C3AED"), c("#5B21B6"), c("#FAF5FF")),
        new BackspaceAccent("teal", "Teal Wave", c("#5EEAD4"), c("#0D9488"), c("#0F766E"), c("#F0FDFA")),
        new BackspaceAccent("lime", "Electric Lime", c("#BEF264"), c("#65A30D"), c("#3F6212"), c("#1A2E05")),
        new BackspaceAccent("rust", "Terracotta", c("#E2725B"), c("#B83B24"), c("#7F2312"), c("#FFF5F0")),
        new BackspaceAccent("pearl", "Pearl White", c("#FFFFFF"), c("#E5E7EB"), c("#CBD5E1"), c("#111827"))
    );

    public static final int CLASSIC_COUNT = 26;
    public static final List<String> FEATURED_IDS = Arrays.asList(
        "arc_armor", "cosmic_four", "vibranium_night",
        "astral_sanctum", "emerald_trickster", "hex_crimson"
    );

    public static boolean isCinematic(TypewriterTheme t) {
        return ALL.indexOf(t) >= CLASSIC_COUNT;
    }

    public static boolean isFeatured(TypewriterTheme t) {
        return FEATURED_IDS.contains(t.id);
    }

    private static volatile TypewriterTheme CUSTOM = buildCustom("My Custom", "#141821", "#2A3242", "#38BDF8");

    public static void syncCustom(Prefs prefs) {
        if (prefs == null) return;
        CUSTOM = buildCustom(
            prefs.getCustomThemeName(),
            prefs.getCustomThemeBg(),
            prefs.getCustomThemeKey(),
            prefs.getCustomThemeAccent()
        );
    }

    public static TypewriterTheme getCustom() { return CUSTOM; }

    public static int safeParseHex(String hex, int fallback) {
        if (hex == null) return fallback;
        String clean = hex.trim();
        if (!clean.startsWith("#")) clean = "#" + clean;
        try {
            if (clean.length() == 7 || clean.length() == 9) return Color.parseColor(clean);
        } catch (Exception ignored) {}
        return fallback;
    }

    private static int mix(int a, int b, float t) {
        float inv = 1f - t;
        int r = Math.round(Color.red(a) * inv + Color.red(b) * t);
        int g = Math.round(Color.green(a) * inv + Color.green(b) * t);
        int bl = Math.round(Color.blue(a) * inv + Color.blue(b) * t);
        return Color.rgb(Math.max(0, Math.min(255, r)), Math.max(0, Math.min(255, g)), Math.max(0, Math.min(255, bl)));
    }

    private static int withAlpha(int col, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(col), Color.green(col), Color.blue(col));
    }

    private static double lum(int col) {
        double r = Color.red(col) / 255.0;
        double g = Color.green(col) / 255.0;
        double b = Color.blue(col) / 255.0;
        r = r <= 0.03928 ? r / 12.92 : Math.pow((r + 0.055) / 1.055, 2.4);
        g = g <= 0.03928 ? g / 12.92 : Math.pow((g + 0.055) / 1.055, 2.4);
        b = b <= 0.03928 ? b / 12.92 : Math.pow((b + 0.055) / 1.055, 2.4);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    public static TypewriterTheme buildCustom(String name, String bgHex, String keyHex, String accentHex) {
        int bg = safeParseHex(bgHex, 0xFF141821);
        int key = safeParseHex(keyHex, 0xFF2A3242);
        int acc = safeParseHex(accentHex, 0xFF38BDF8);
        boolean dark = lum(bg) < 0.36;
        int deckBottom = dark ? mix(bg, Color.BLACK, 0.28f) : mix(bg, Color.BLACK, 0.10f);
        int toolbarBg = dark ? mix(bg, Color.BLACK, 0.14f) : mix(bg, Color.WHITE, 0.35f);
        int text = dark ? 0xFFF4F6FA : 0xFF1A1E24;
        int muted = dark ? mix(bg, Color.WHITE, 0.62f) : mix(bg, Color.BLACK, 0.56f);
        int capCenter = key;
        int capEdge = dark ? mix(key, Color.BLACK, 0.22f) : mix(key, Color.BLACK, 0.09f);
        int keyInk = lum(key) < 0.38 ? 0xFFF5F7FA : 0xFF181C22;
        int rimLight = mix(acc, Color.WHITE, dark ? 0.55f : 0.70f);
        int rimMid = mix(acc, key, 0.45f);
        int rimDark = dark ? mix(key, Color.BLACK, 0.48f) : mix(key, Color.BLACK, 0.30f);
        int bsTop = mix(acc, Color.WHITE, 0.22f);
        int bsBottom = mix(acc, Color.BLACK, 0.28f);
        int bsInk = lum(acc) < 0.42 ? 0xFFF8FAFC : 0xFF14181F;
        int drawerBg = dark ? mix(bg, Color.BLACK, 0.20f) : mix(bg, Color.WHITE, 0.18f);
        int drawerCard = dark ? mix(key, bg, 0.45f) : Color.WHITE;
        int border = withAlpha(acc, dark ? 0x42 : 0x33);
        int accentSoft = withAlpha(acc, dark ? 0x38 : 0x26);
        int accentInk = dark ? mix(acc, Color.WHITE, 0.30f) : mix(acc, Color.BLACK, 0.28f);
        String label = (name == null || name.trim().isEmpty()) ? "My Custom" : name.trim();
        return new TypewriterTheme("custom", label, "Custom", "User theme",
            bg, deckBottom, toolbarBg, border, text, muted,
            rimLight, rimMid, rimDark, capCenter, capEdge, withAlpha(acc, 0x46), keyInk,
            bsTop, acc, bsBottom, bsInk,
            mix(acc, Color.WHITE, 0.45f), mix(key, Color.GRAY, 0.45f), mix(bg, Color.BLACK, 0.40f),
            dark ? 0x94000000 : 0x3D1A1E24, dark ? mix(bg, Color.BLACK, 0.50f) : mix(bg, Color.BLACK, 0.72f),
            mix(acc, key, 0.50f), mix(acc, Color.WHITE, 0.55f), mix(bg, Color.BLACK, 0.25f),
            drawerBg, drawerCard, border, acc, accentSoft, accentInk,
            withAlpha(text, 0x6B), dark ? mix(key, Color.WHITE, 0.06f) : Color.WHITE, dark);
    }

    public static TypewriterTheme byId(String id) {
        if ("custom".equals(id)) return CUSTOM;
        for (TypewriterTheme t : ALL) if (t.id.equals(id)) return t;
        return ALL.get(0);
    }

    public static BackspaceAccent bsById(String id) {
        for (BackspaceAccent b : BS_ACCENTS) if (b.id.equals(id)) return b;
        return BS_ACCENTS.get(0);
    }
}
