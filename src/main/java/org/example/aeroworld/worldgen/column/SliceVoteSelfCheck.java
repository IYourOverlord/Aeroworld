package org.example.aeroworld.worldgen.column;

import java.util.List;

import org.example.aeroworld.worldgen.column.SliceVote.Seg;

public final class SliceVoteSelfCheck {

    private static Seg<String> s(int bottom, int top, String v) { return new Seg<>(bottom, top, v); }

    private static List<Seg<String>> vote(List<List<Seg<String>>> cols) {
        return SliceVote.vote(cols, v -> v, "air"::equals);
    }

    public static void main(String[] args) {
        var r = vote(List.of(
                List.of(s(0, 10, "grass")),
                List.of(s(0, 10, "grass")),
                List.of(s(0, 10, "grass"), s(100, 110, "stone"))));
        assert r.equals(List.of(s(0, 10, "grass"), s(100, 110, "stone"))) : r;

        r = vote(List.of(List.of(s(0, 10, "sand")), List.of(s(0, 10, "grass")), List.of(s(0, 10, "grass"))));
        assert r.equals(List.of(s(0, 10, "grass"))) : r;

        r = vote(List.of(List.of(s(0, 10, "sand")), List.of(s(0, 10, "grass"))));
        assert r.equals(List.of(s(0, 10, "sand"))) : r;

        r = vote(List.of(List.of(s(0, 5, "stone"), s(5, 10, "stone")), List.of(s(0, 10, "stone"))));
        assert r.equals(List.of(s(0, 10, "stone"))) : r;

        r = vote(List.of(List.of(s(0, 10, "air")), List.of(s(0, 10, "stone"))));
        assert r.equals(List.of(s(0, 10, "stone"))) : r;

        r = vote(List.of(List.of(s(0, 4, "stone"), s(8, 12, "stone")), List.of(s(0, 4, "stone"), s(8, 12, "stone"))));
        assert r.equals(List.of(s(0, 4, "stone"), s(8, 12, "stone"))) : r;
        assert vote(List.of(List.<Seg<String>>of(), List.<Seg<String>>of())).isEmpty();

        var c = SliceVote.carve(List.of(s(0, 10, "stone"), s(12, 30, "leaves")), 10, 20, "pillar");
        assert c.equals(List.of(s(0, 10, "stone"), s(10, 20, "pillar"), s(20, 30, "leaves"))) : c;
        c = SliceVote.carve(List.of(s(0, 10, "stone")), 4, 6, "pillar");
        assert c.equals(List.of(s(0, 4, "stone"), s(4, 6, "pillar"), s(6, 10, "stone"))) : c;
        assert SliceVote.carve(List.<Seg<String>>of(), 5, 9, "pillar").equals(List.of(s(5, 9, "pillar")));

        var cols = List.of(
                List.of(s(0, 10, "stone")),
                List.of(s(0, 20, "stone")),
                List.of(s(0, 30, "stone"), s(100, 110, "isle")));
        r = SliceVote.vote(cols, v -> v, "air"::equals, 50);
        assert r.equals(List.of(s(0, 20, "stone"), s(100, 110, "isle"))) : r;
        r = SliceVote.vote(cols, v -> v, "air"::equals);
        assert r.equals(List.of(s(0, 30, "stone"), s(100, 110, "isle"))) : r;

        var q = SliceVote.quantizeTop(List.of(s(0, 3, "stone"), s(3, 5, "dirt"), s(5, 6, "grass")), 301, 0, 2, "water"::equals);
        assert q.equals(List.of(s(0, 3, "stone"), s(3, 4, "dirt"), s(4, 5, "grass"))) : q;
        var even = List.of(s(0, 4, "stone"), s(4, 5, "grass"));
        assert SliceVote.quantizeTop(even, 301, 0, 2, "water"::equals) == even;
        var sea = List.of(s(-9, -4, "sand"), s(-4, 1, "water"));
        assert SliceVote.quantizeTop(sea, 301, 0, 2, "water"::equals) == sea;
        assert SliceVote.quantizeTop(List.of(s(-3, 1, "water")), 301, -9, 2, "water"::equals).size() == 1;
        q = SliceVote.quantizeTop(List.of(s(0, 8, "stone"), s(400, 407, "isle")), 301, 0, 2, "water"::equals);
        assert q.equals(List.of(s(0, 7, "stone"), s(400, 407, "isle"))) : q;

        var cols2 = List.of(
                List.of(s(0, 5, "stone"), s(5, 6, "grass")),
                List.of(s(0, 4, "stone"), s(4, 5, "sand")),
                List.of(s(0, 4, "stone"), s(4, 5, "sand")));
        var top = List.of(s(0, 5, "stone"), s(5, 6, "grass"));
        r = SliceVote.unifyGround(cols2, top, 301, 0, v -> v, "water"::equals);
        assert r.equals(List.of(s(0, 5, "stone"), s(5, 6, "sand"))) : r;
        var seaCols = List.of(List.of(s(-9, -4, "sand"), s(-4, 1, "water")));
        var seaVoted = List.of(s(-9, -4, "sand"), s(-4, 1, "water"));
        assert SliceVote.unifyGround(seaCols, seaVoted, 301, 0, v -> v, "water"::equals) == seaVoted;
        r = SliceVote.unifyGround(List.of(List.of(s(0, 3, "sand")), List.of(s(0, 3, "grass"))), List.of(s(0, 3, "grass")), 301, 0, v -> v, "water"::equals);
        assert r.equals(List.of(s(0, 3, "sand"))) : r;

        System.out.println("SliceVoteSelfCheck: all checks passed (19/19)");
    }
}
