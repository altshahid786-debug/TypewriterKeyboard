package com.typewriter.keyboard;

import android.graphics.Color;
import java.util.Arrays;
import java.util.List;

/**
 * 26 handcrafted vintage & modern mechanical typewriter color themes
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
            c("#6BF5EDFF"), c("#2F1F44"), true)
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

    public static TypewriterTheme byId(String id) {
        for (TypewriterTheme t : ALL) if (t.id.equals(id)) return t;
        return ALL.get(0);
    }

    public static BackspaceAccent bsById(String id) {
        for (BackspaceAccent b : BS_ACCENTS) if (b.id.equals(id)) return b;
        return BS_ACCENTS.get(0);
    }
}
