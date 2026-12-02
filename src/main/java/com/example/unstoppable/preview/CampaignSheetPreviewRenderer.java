package com.example.unstoppable.preview;

import com.example.unstoppable.domain.PlayerMode;
import com.example.unstoppable.service.CampaignSheet;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;

/**
 * Draws a shareable PNG of the read-only campaign sheet. Social crawlers fetch
 * this through {@code /join/{token}/preview.png} when a public invite link is
 * posted.
 *
 * <p>The renderer is deliberately independent of Vaadin and the web layer so
 * it can be exercised in unit tests and, if needed, reused for exports. It uses
 * Java2D and logical fonts; the production JRE image ships DejaVu, which keeps
 * the output stable enough for previews across crawlers.
 */
@Component
public final class CampaignSheetPreviewRenderer {

    /** Standard social image width. Height grows with the sheet. */
    public static final int WIDTH = 1200;

    /** Guard against pathological sheets; previews are truncated if exceeded. */
    static final int MAX_HEIGHT = 12_000;

    private static final int PAGE_MARGIN = 24;
    private static final int PAD = 40;
    private static final int MAX_NAME_LINES = 2;

    private static final Color BG = new Color(0x08_0b_0e);
    private static final Color PAPER = new Color(0xe8_dd_c4);
    private static final Color PAPER_2 = new Color(0xf1_e8_d4);
    private static final Color INK = new Color(0x24_1d_15);
    private static final Color MUTED = new Color(0x6f_62_50);
    private static final Color FAINT = new Color(0x8d_81_6c);
    private static final Color LINE = new Color(36, 29, 21, 70);
    private static final Color ACCENT = new Color(0xb0_1e_24);
    private static final Color ACCENT_TEXT = new Color(0xf1_e8_d4);
    private static final Color GOLD = new Color(0x8a_5f_00);
    private static final Color DANGER = new Color(0xa3_20_24);

    private static final Font BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    private static final Font SMALL = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    private static final Font TINY = new Font(Font.SANS_SERIF, Font.PLAIN, 11);
    private static final Font BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 14);
    private static final Font TITLE = new Font(Font.SANS_SERIF, Font.BOLD, 20);
    private static final Font PARTY = new Font(Font.SANS_SERIF, Font.BOLD, 46);
    private static final Font EYEBROW = new Font(Font.SANS_SERIF, Font.BOLD, 13);
    private static final Font STAT_VALUE = new Font(Font.SANS_SERIF, Font.BOLD, 30);

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, uuuu",
            Locale.ENGLISH);

    public Rendered render(CampaignSheet sheet, String shareUrl) {
        Graphics2D metrics = metricsGraphics();
        try {
            Cursor measure = new Cursor(null, metrics);
            measure.y = PAGE_MARGIN;
            drawContent(measure, sheet, shareUrl);

            int height = Math.max(630, Math.min(MAX_HEIGHT, measure.y + PAGE_MARGIN));
            BufferedImage image = new BufferedImage(WIDTH, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            try {
                applyHints(g);
                paintBackdrop(g, height);

                Cursor cursor = new Cursor(g, metrics);
                cursor.y = PAGE_MARGIN;
                drawContent(cursor, sheet, shareUrl);
            } finally {
                g.dispose();
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream(256 * 1024);
            ImageIO.write(image, "png", out);
            return new Rendered(out.toByteArray(), WIDTH, height);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not encode the preview image", exception);
        } finally {
            metrics.dispose();
        }
    }

    private static Graphics2D metricsGraphics() {
        Graphics2D metrics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB)
                .createGraphics();
        applyHints(metrics);
        return metrics;
    }

    private static void applyHints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    private void paintBackdrop(Graphics2D g, int height) {
        g.setColor(BG);
        g.fillRect(0, 0, WIDTH, height);
        g.setColor(PAPER);
        g.fillRoundRect(PAGE_MARGIN, PAGE_MARGIN,
                WIDTH - 2 * PAGE_MARGIN, height - 2 * PAGE_MARGIN, 10, 10);
        g.setColor(ACCENT);
        g.fillRect(PAGE_MARGIN, PAGE_MARGIN, WIDTH - 2 * PAGE_MARGIN, 6);
    }

    private void drawContent(Cursor c, CampaignSheet sheet, String shareUrl) {
        c.y = PAGE_MARGIN + 6;
        drawHeader(c, sheet);
        drawScoreboard(c, sheet);
        drawFloorGrid(c, sheet);
        drawPlayers(c, sheet);
        drawAchievements(c, sheet);
        drawPurchases(c, sheet);
        drawAttempts(c, sheet);
        drawFooter(c, sheet, shareUrl);
    }

    // ---- header ------------------------------------------------------------

    private void drawHeader(Cursor c, CampaignSheet sheet) {
        int x = c.left();
        int right = c.right();
        int top = c.y + 34;

        c.text("DUNGEON CRAWLER CARL  ·  UNSTOPPABLE", EYEBROW, ACCENT, x, top);
        String label = "CAMPAIGN SHEET";
        c.textRight(label, EYEBROW, FAINT, right, top);

        top += 26;
        int titleWidth = c.width() - 260;
        List<String> titleLines = wrap(sheet.partyName(), c.metrics(PARTY), titleWidth,
                MAX_NAME_LINES);
        for (String line : titleLines) {
            c.text(line, PARTY, INK, x, top);
            top += c.lineHeight(PARTY);
        }
        if (titleLines.isEmpty()) {
            top += c.lineHeight(PARTY);
        }

        top += 6;
        int pillX = x;
        pillX += pill(c, "DIFFICULTY: " + sheet.difficulty().label().toUpperCase(Locale.ROOT),
                ACCENT, ACCENT_TEXT, pillX, top);
        pillX += 8;
        pillX += pill(c, sheet.status().name().equals("COMPLETED")
                        ? "COMPLETE" : "IN PROGRESS",
                PAPER_2, INK, pillX, top);
        pillX += 8;
        pill(c, sheet.playerMode() == PlayerMode.SOLO ? "SOLO" : "2-PLAYER CO-OP",
                PAPER_2, INK, pillX, top);

        c.y = top + 34;
        c.rule(x, right);
        c.y += 22;
    }

    private int pill(Cursor c, String text, Color fill, Color ink, int x, int top) {
        Font font = new Font(Font.SANS_SERIF, Font.BOLD, 11);
        FontMetrics fm = c.metrics(font);
        int w = fm.stringWidth(text) + 20;
        int h = 24;
        if (c.g != null) {
            c.g.setColor(fill);
            c.g.fillRoundRect(x, top, w, h, 12, 12);
        }
        c.text(text, font, ink, x + 10, top + 5);
        return w;
    }

    // ---- scoreboard --------------------------------------------------------

    private void drawScoreboard(Cursor c, CampaignSheet sheet) {
        int x = c.left();
        int y = c.y;
        int gap = 12;
        int cardWidth = (c.width() - 4 * gap) / 5;
        int cardHeight = 84;

        statCard(c, x, y, cardWidth, cardHeight, "AVAILABLE XP",
                sheet.totals().availableXp(), "Spendable", true);
        x += cardWidth + gap;
        statCard(c, x, y, cardWidth, cardHeight, "FINAL SCORE",
                sheet.totals().finalScore(), "With difficulty bonus", false);
        x += cardWidth + gap;
        statCard(c, x, y, cardWidth, cardHeight, "FLOOR XP",
                sheet.totals().floorScoreTotal(), "Earned on all floors", false);
        x += cardWidth + gap;
        statCard(c, x, y, cardWidth, cardHeight, "SPENT XP",
                sheet.totals().spentXp(), "Permanent benefits", false);
        x += cardWidth + gap;
        statCard(c, x, y, cardWidth, cardHeight, "DEFEATS",
                sheet.totals().totalDefeats(), "−3 each", false);

        c.y = y + cardHeight + 26;
    }

    private void statCard(Cursor c, int x, int y, int w, int h, String label,
            int value, String hint, boolean accent) {
        if (c.g != null) {
            c.g.setColor(PAPER_2);
            c.g.fillRoundRect(x, y, w, h, 6, 6);
            c.g.setColor(accent ? ACCENT : LINE);
            c.g.setStroke(new BasicStroke(accent ? 2f : 1f));
            c.g.drawRoundRect(x, y, w, h, 6, 6);
        }
        c.text(label, TINY, accent ? ACCENT : MUTED, x + 14, y + 12);
        c.text(Integer.toString(value), STAT_VALUE, INK, x + 14, y + 30);
        c.text(hint, TINY, FAINT, x + 14, y + h - 20);
    }

    // ---- floor grid --------------------------------------------------------

    private void drawFloorGrid(Cursor c, CampaignSheet sheet) {
        int x = c.left();
        int width = c.width();
        int labelWidth = 180;
        int cells = maxFloor(sheet);

        c.sectionTitle("SIDE A — CAMPAIGN PROGRESS", null);
        if (cells == 0) {
            c.text("No floors configured yet.", BODY, MUTED, x, c.y);
            c.y += c.lineHeight(BODY) + 20;
            return;
        }
        int cellWidth = (width - labelWidth) / cells;

        int rowHeight = 28;
        int top = c.y;
        if (c.g != null) {
            c.g.setColor(PAPER_2);
            c.g.fillRoundRect(x, top, width, rowHeight * 4, 4, 4);
        }

        c.text("FLOOR", TINY, MUTED, x + 12, top + 8);
        for (int i = 1; i <= cells; i++) {
            c.text(ordinal(i), BOLD, INK, x + labelWidth + (i - 1) * cellWidth + 10,
                    top + 7);
        }
        top += rowHeight;

        c.rowLabel("Floor score", x, top, labelWidth, rowHeight);
        for (int i = 0; i < cells; i++) {
            CampaignSheet.FloorView floor = sheet.floors().get(i);
            c.text(Integer.toString(floor.floorScore()), BODY, INK,
                    x + labelWidth + i * cellWidth + 10, top + 7);
        }
        top += rowHeight;

        c.rowLabel("Defeats", x, top, labelWidth, rowHeight);
        for (int i = 0; i < cells; i++) {
            int defeats = sheet.floors().get(i).defeats();
            c.text(Integer.toString(defeats), BODY, defeats > 0 ? DANGER : MUTED,
                    x + labelWidth + i * cellWidth + 10, top + 7);
        }
        top += rowHeight;

        c.rowLabel("Completed", x, top, labelWidth, rowHeight);
        for (int i = 0; i < cells; i++) {
            CampaignSheet.FloorView floor = sheet.floors().get(i);
            c.text(floor.completed() ? "CLEARED" : "—", TINY,
                    floor.completed() ? GOLD : FAINT,
                    x + labelWidth + i * cellWidth + 10, top + 8);
        }
        top += rowHeight;

        if (c.g != null) {
            c.g.setColor(LINE);
            c.g.setStroke(new BasicStroke(1f));
            for (int row = 1; row < 4; row++) {
                c.g.drawLine(x, c.y + row * rowHeight, x + width, c.y + row * rowHeight);
            }
            for (int i = 1; i < cells; i++) {
                int lineX = x + labelWidth + i * cellWidth;
                c.g.drawLine(lineX, c.y, lineX, c.y + rowHeight * 4);
            }
        }
        c.y = top + 26;
    }

    private static int maxFloor(CampaignSheet sheet) {
        return Math.min(9, sheet.floors().size());
    }

    private static String ordinal(int floor) {
        return switch (floor) {
            case 1 -> "1st";
            case 2 -> "2nd";
            case 3 -> "3rd";
            default -> floor + "th";
        };
    }

    // ---- players -----------------------------------------------------------

    private void drawPlayers(Cursor c, CampaignSheet sheet) {
        for (CampaignSheet.PlayerView player : sheet.players()) {
            String heading = sheet.playerMode() == PlayerMode.SOLO
                    ? "PLAYER"
                    : "PLAYER " + player.seat();
            if (player.crawler() != null && !player.crawler().isBlank()) {
                heading += " — " + player.crawler();
            }
            c.sectionTitle(heading, null);

            String stats = statLine(player);
            for (String line : wrap(stats, c.metrics(BODY), c.width(), 2)) {
                c.text(line, BODY, INK, c.left(), c.y);
                c.y += c.lineHeight(BODY);
            }
            String signatures = "Signatures: " + blank(player.signatureLevel1())
                    + " / " + blank(player.signatureLevel2());
            for (String line : wrap(signatures, c.metrics(SMALL), c.width(), 2)) {
                c.text(line, SMALL, MUTED, c.left(), c.y);
                c.y += c.lineHeight(SMALL);
            }
            c.y += 10;

            drawDeck(c, player);
            c.y += 20;
        }
    }

    private String statLine(CampaignSheet.PlayerView player) {
        List<String> parts = new ArrayList<>();
        parts.add("Race " + blank(player.race()));
        parts.add("Class " + blank(player.crawlerClass()));
        parts.add("Health " + player.startingHealth());
        parts.add("Mana " + player.startingMana());
        parts.add("Gold " + player.startingGold());
        return String.join("   ·   ", parts);
    }

    private void drawDeck(Cursor c, CampaignSheet.PlayerView player) {
        int x = c.left();
        int width = c.width();
        int gap = 18;
        int columnWidth = (width - gap) / 2;
        List<CampaignSheet.DeckSlotView> deck = player.deck();
        int perColumn = (deck.size() + 1) / 2;
        int rowHeight = 22;

        for (int index = 0; index < deck.size(); index++) {
            int column = index / Math.max(1, perColumn);
            int row = index % Math.max(1, perColumn);
            int columnX = x + column * (columnWidth + gap);
            int rowY = c.y + row * rowHeight;
            CampaignSheet.DeckSlotView slot = deck.get(index);

            c.text(Integer.toString(slot.position()), TINY, FAINT, columnX, rowY + 4);

            String base = fit(slot.baseCard(), c.metrics(BOLD), 148);
            c.text(base, BOLD, INK, columnX + 22, rowY + 4);

            String flags = flags(slot);
            FontMetrics flagMetrics = c.metrics(TINY);
            int flagWidth = flags.isBlank() ? 0 : flagMetrics.stringWidth(flags);
            String detail = detail(slot);
            int detailX = columnX + 22 + 150;
            int detailWidth = columnWidth - (detailX - columnX) - flagWidth - 12;
            if (!detail.isBlank() && detailWidth > 40) {
                c.text(fit(detail, c.metrics(TINY), detailWidth), TINY, MUTED,
                        detailX, rowY + 5);
            }
            if (!flags.isBlank()) {
                c.textRight(flags, TINY, slot.eliminated() ? DANGER : GOLD,
                        columnX + columnWidth - 8, rowY + 5);
            }
        }

        int rows = Math.max(1, perColumn);
        if (c.g != null) {
            c.g.setColor(LINE);
            c.g.setStroke(new BasicStroke(1f));
            for (int row = 1; row < rows; row++) {
                int y = c.y + row * rowHeight;
                c.g.drawLine(x, y, x + width, y);
            }
        }
        c.y += rows * rowHeight;
    }

    private static String detail(CampaignSheet.DeckSlotView slot) {
        List<String> parts = new ArrayList<>();
        if (slot.cardName() != null && !slot.cardName().isBlank()
                && !slot.cardName().equals(slot.baseCard())) {
            parts.add(slot.cardName());
        }
        if (slot.upgradeName() != null && !slot.upgradeName().isBlank()) {
            parts.add("↑ " + slot.upgradeName());
        }
        return String.join(" · ", parts);
    }

    private static String flags(CampaignSheet.DeckSlotView slot) {
        List<String> flags = new ArrayList<>();
        if (slot.eliminated()) {
            flags.add("OUT");
        }
        if (slot.mastered()) {
            flags.add("MASTERED");
        }
        if (slot.extraStartingHand()) {
            flags.add("+HAND");
        }
        return String.join(" ", flags);
    }

    // ---- achievements ------------------------------------------------------

    private void drawAchievements(Cursor c, CampaignSheet sheet) {
        List<CampaignSheet.AchievementView> achievements = new ArrayList<>();
        for (CampaignSheet.FloorView floor : sheet.floors()) {
            achievements.addAll(floor.achievements());
        }
        int xp = achievements.stream().mapToInt(CampaignSheet.AchievementView::xp).sum();
        c.sectionTitle("ACHIEVEMENTS", achievements.isEmpty() ? null : xp + " XP RECORDED");
        if (achievements.isEmpty()) {
            c.text("No achievements recorded yet.", BODY, MUTED, c.left(), c.y);
            c.y += c.lineHeight(BODY) + 20;
            return;
        }

        int limit = Math.min(achievements.size(), 80);
        int rowHeight = 20;
        int gap = 18;
        int columnWidth = (c.width() - gap) / 2;
        int perColumn = (limit + 1) / 2;
        for (int index = 0; index < limit; index++) {
            int column = index / perColumn;
            int row = index % perColumn;
            int columnX = c.left() + column * (columnWidth + gap);
            int rowY = c.y + row * rowHeight;
            CampaignSheet.AchievementView achievement = achievements.get(index);
            c.text("F" + achievement.floorNumber(), TINY, FAINT, columnX, rowY + 3);
            String name = fit(achievement.name(), c.metrics(BODY), columnWidth - 80);
            c.text(name, BODY, INK, columnX + 24, rowY + 2);
            c.text("+" + achievement.xp(), BOLD, GOLD,
                    columnX + columnWidth - 34, rowY + 2);
        }
        c.y += Math.max(1, perColumn) * rowHeight;
        if (achievements.size() > limit) {
            c.text("+" + (achievements.size() - limit) + " more achievements",
                    TINY, MUTED, c.left(), c.y + 4);
            c.y += rowHeight;
        }
        c.y += 22;
    }

    // ---- purchases ---------------------------------------------------------

    private void drawPurchases(Cursor c, CampaignSheet sheet) {
        c.sectionTitle("PERMANENT BENEFITS",
                sheet.purchases().isEmpty() ? null : sheet.totals().spentXp() + " XP SPENT");
        if (sheet.purchases().isEmpty()) {
            c.text("No permanent benefits purchased yet.", BODY, MUTED, c.left(), c.y);
            c.y += c.lineHeight(BODY) + 20;
            return;
        }

        int limit = Math.min(sheet.purchases().size(), 50);
        boolean showPlayer = sheet.playerMode() != PlayerMode.SOLO;
        int seatWidth = showPlayer ? 60 : 0;
        int costWidth = 60;
        int benefitWidth = 430;
        int rowHeight = 20;
        for (int index = 0; index < limit; index++) {
            CampaignSheet.PurchaseView purchase = sheet.purchases().get(index);
            int x = c.left();
            if (showPlayer) {
                c.text("P" + purchase.seat(), TINY, MUTED, x, c.y + 3);
                x += seatWidth;
            }
            String benefit = purchase.benefit().label();
            if (purchase.xValue() != null) {
                benefit += " (X = " + purchase.xValue() + ")";
            }
            c.text(fit(benefit, c.metrics(BODY), benefitWidth), BODY, INK, x, c.y + 2);
            c.text(Integer.toString(purchase.cost()), BOLD, GOLD,
                    c.left() + seatWidth + benefitWidth + 8, c.y + 2);
            String target = purchase.targetCard() == null ? "" : purchase.targetCard();
            if (purchase.upgradeName() != null && !purchase.upgradeName().isBlank()) {
                target = target.isBlank()
                        ? "↑ " + purchase.upgradeName()
                        : target + " ↑ " + purchase.upgradeName();
            }
            int targetX = c.left() + seatWidth + benefitWidth + 8 + costWidth;
            c.text(fit(target, c.metrics(SMALL), c.right() - targetX), SMALL, MUTED,
                    targetX, c.y + 3);
            c.y += rowHeight;
        }
        if (sheet.purchases().size() > limit) {
            c.text("+" + (sheet.purchases().size() - limit) + " more purchases",
                    TINY, MUTED, c.left(), c.y + 2);
            c.y += rowHeight;
        }
        c.y += 22;
    }

    // ---- attempts ----------------------------------------------------------

    private void drawAttempts(Cursor c, CampaignSheet sheet) {
        List<CampaignSheet.AttemptView> attempts = new ArrayList<>();
        List<Integer> floors = new ArrayList<>();
        for (CampaignSheet.FloorView floor : sheet.floors()) {
            for (CampaignSheet.AttemptView attempt : floor.attempts()) {
                attempts.add(attempt);
                floors.add(floor.floorNumber());
            }
        }
        c.sectionTitle("ATTEMPT LOG", attempts.isEmpty() ? null : attempts.size() + " TOTAL");
        if (attempts.isEmpty()) {
            c.text("No sessions logged yet.", BODY, MUTED, c.left(), c.y);
            c.y += c.lineHeight(BODY) + 18;
            return;
        }

        int limit = Math.min(attempts.size(), 40);
        int rowHeight = 20;
        for (int index = 0; index < limit; index++) {
            int x = c.left();
            c.text("F" + floors.get(index), TINY, FAINT, x, c.y + 3);
            x += 26;
            c.text(DATE.format(attempts.get(index).playedAt()), SMALL, MUTED, x, c.y + 3);
            x += 110;
            boolean success = attempts.get(index).successful();
            c.text(success ? "CLEARED" : "DEFEAT", TINY, success ? GOLD : DANGER,
                    x, c.y + 3);
            x += 66;
            String notes = blank(attempts.get(index).notes());
            c.text(fit(notes, c.metrics(SMALL), c.right() - x), SMALL, MUTED, x, c.y + 3);
            c.y += rowHeight;
        }
        if (attempts.size() > limit) {
            c.text("+" + (attempts.size() - limit) + " more attempts",
                    TINY, MUTED, c.left(), c.y + 2);
            c.y += rowHeight;
        }
        c.y += 18;
    }

    // ---- footer ------------------------------------------------------------

    private void drawFooter(Cursor c, CampaignSheet sheet, String shareUrl) {
        c.y += 4;
        c.rule(c.left(), c.right());
        c.y += 12;
        c.text("View the full sheet: " + shareUrl, TINY, MUTED, c.left(), c.y);
        c.textRight("Generated " + DATE.format(LocalDate.now()), TINY, FAINT,
                c.right(), c.y);
        c.y += c.lineHeight(TINY) + 10;
    }

    // ---- helpers -----------------------------------------------------------

    private static String blank(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private static String fit(String text, FontMetrics fm, int maxWidth) {
        if (text == null) {
            return "";
        }
        if (fm.stringWidth(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "…";
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end) + ellipsis) > maxWidth) {
            end--;
        }
        return text.substring(0, end) + ellipsis;
    }

    private static List<String> wrap(String text, FontMetrics fm, int maxWidth, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return lines;
        }
        for (String paragraph : text.split("\\R")) {
            String remaining = paragraph.trim();
            while (!remaining.isEmpty() && lines.size() < maxLines) {
                if (fm.stringWidth(remaining) <= maxWidth) {
                    lines.add(remaining);
                    remaining = "";
                } else {
                    int end = remaining.length();
                    while (end > 1 && fm.stringWidth(remaining.substring(0, end)) > maxWidth) {
                        end--;
                    }
                    int space = remaining.lastIndexOf(' ', end);
                    if (space > 0) {
                        end = space;
                    }
                    lines.add(remaining.substring(0, end).trim());
                    remaining = remaining.substring(end).trim();
                }
            }
            if (lines.size() >= maxLines) {
                break;
            }
        }
        return lines;
    }

    private static final class Cursor {
        final Graphics2D g;
        final Graphics2D metrics;
        int y;

        Cursor(Graphics2D g, Graphics2D metrics) {
            this.g = g;
            this.metrics = metrics;
        }

        int left() {
            return PAGE_MARGIN + PAD;
        }

        int right() {
            return WIDTH - PAGE_MARGIN - PAD;
        }

        int width() {
            return right() - left();
        }

        FontMetrics metrics(Font font) {
            return metrics.getFontMetrics(font);
        }

        int lineHeight(Font font) {
            return metrics(font).getHeight();
        }

        void text(String value, Font font, Color color, int x, int top) {
            if (g == null || value == null || value.isEmpty()) {
                return;
            }
            g.setFont(font);
            g.setColor(color);
            g.drawString(value, x, top + metrics(font).getAscent());
        }

        void textRight(String value, Font font, Color color, int right, int top) {
            if (g == null) {
                return;
            }
            FontMetrics fm = metrics(font);
            text(value, font, color, right - fm.stringWidth(value), top);
        }

        void rule(int x1, int x2) {
            if (g == null) {
                return;
            }
            g.setColor(LINE);
            g.setStroke(new BasicStroke(1f));
            g.drawLine(x1, y, x2, y);
        }

        void sectionTitle(String title, String trailing) {
            y += 8;
            text(title, TITLE, INK, left(), y);
            if (trailing != null) {
                textRight(trailing, EYEBROW, GOLD, right(), y + 5);
            }
            y += lineHeight(TITLE) + 8;
        }

        void rowLabel(String label, int x, int top, int width, int rowHeight) {
            if (g != null && top > y) {
                g.setColor(LINE);
                g.drawLine(x, top, x + width, top);
            }
            text(label, SMALL, MUTED, x + 12, top + 8);
        }
    }

    public record Rendered(byte[] png, int width, int height) {
    }
}
