package org;

import java.util.*;

public class BingoData {
    private static final Map<String, Set<BingoItem>> teamsItems = new HashMap<>();

    public static class CompletedLine {
        public enum LineType { HORIZONTAL, VERTICAL, DIAGONAL }
        private final LineType type;
        private final int index;

        public CompletedLine(LineType type, int index) { this.type = type; this.index = index; }
        public LineType getType() { return type; }
        public int getIndex() { return index; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof CompletedLine that)) return false;
            return index == that.index && type == that.type;
        }
        @Override
        public int hashCode() { return Objects.hash(type, index); }
    }

    public static boolean hasTeamItem(Team team, BingoItem item) {
        return teamsItems.getOrDefault(team.getName(), new HashSet<>()).contains(item);
    }

    public static void addTeamItem(Team team, BingoItem item) {
        teamsItems.computeIfAbsent(team.getName(), k -> new HashSet<>()).add(item);
    }

    public static void removeTeamItem(Team team, BingoItem item) {
        teamsItems.computeIfAbsent(team.getName(), k -> new HashSet<>()).remove(item);
    }

    public static Set<BingoItem> getTeamItems(Team team) {
        return teamsItems.getOrDefault(team.getName(), new HashSet<>());
    }

    public static int getTeamPoints(Team team) {
        Set<BingoItem> teamItems = teamsItems.getOrDefault(team.getName(), new HashSet<>());
        List<BingoItem> bingoItems = BingoCard.getActiveCard();
        int points = teamItems.size();
        points += getCompletedLinesCount(teamItems, bingoItems) * 2;
        if (teamItems.size() == bingoItems.size()) points += 5;
        return points;
    }

    public static int getCompletedLinesCount(Set<BingoItem> teamItems, List<BingoItem> bingoItems) {
        int lines = 0;
        for (int f = 0; f < 5; f++) if (isHorizontalLineComplete(teamItems, bingoItems, f)) lines++;
        for (int c = 0; c < 5; c++) if (isVerticalLineComplete(teamItems, bingoItems, c)) lines++;
        if (isDiagonal1Complete(teamItems, bingoItems)) lines++;
        if (isDiagonal2Complete(teamItems, bingoItems)) lines++;
        return lines;
    }

    public static Set<CompletedLine> getCompletedLines(Set<BingoItem> teamItems, List<BingoItem> bingoItems) {
        Set<CompletedLine> result = new HashSet<>();
        for (int f = 0; f < 5; f++)
            if (isHorizontalLineComplete(teamItems, bingoItems, f))
                result.add(new CompletedLine(CompletedLine.LineType.HORIZONTAL, f));
        for (int c = 0; c < 5; c++)
            if (isVerticalLineComplete(teamItems, bingoItems, c))
                result.add(new CompletedLine(CompletedLine.LineType.VERTICAL, c));
        if (isDiagonal1Complete(teamItems, bingoItems))
            result.add(new CompletedLine(CompletedLine.LineType.DIAGONAL, 0));
        if (isDiagonal2Complete(teamItems, bingoItems))
            result.add(new CompletedLine(CompletedLine.LineType.DIAGONAL, 1));
        return result;
    }

    private static boolean isHorizontalLineComplete(Set<BingoItem> items, List<BingoItem> card, int row) {
        for (int col = 0; col < 5; col++) if (!items.contains(card.get(row * 5 + col))) return false;
        return true;
    }

    private static boolean isVerticalLineComplete(Set<BingoItem> items, List<BingoItem> card, int col) {
        for (int row = 0; row < 5; row++) if (!items.contains(card.get(row * 5 + col))) return false;
        return true;
    }

    private static boolean isDiagonal1Complete(Set<BingoItem> items, List<BingoItem> card) {
        for (int idx : new int[]{0, 6, 12, 18, 24}) if (!items.contains(card.get(idx))) return false;
        return true;
    }

    private static boolean isDiagonal2Complete(Set<BingoItem> items, List<BingoItem> card) {
        for (int idx : new int[]{4, 8, 12, 16, 20}) if (!items.contains(card.get(idx))) return false;
        return true;
    }

    /** Nueva partida: ningún equipo arrastra ítems de la anterior (se guardan por nombre de equipo). */
    public static void resetAll() {
        teamsItems.clear();
    }

    /** Los ítems van por nombre: al renombrar un equipo se mueven con él. */
    public static void renameTeam(String oldName, String newName) {
        Set<BingoItem> items = teamsItems.remove(oldName);
        if (items != null) teamsItems.put(newName, items);
    }

    public static void resetTeamItems(Team team) {
        if (team == null) return;
        Set<BingoItem> items = teamsItems.get(team.getName());
        if (items != null) items.clear();
        else teamsItems.put(team.getName(), new HashSet<>());
        BingoScoreboard.updateTeamScoreboard(team);
    }
}
