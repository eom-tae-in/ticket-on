package com.ticketon.domain.event;

import java.util.Objects;

/** 두 글 사이에 바뀐 글자 수 — 지운 글자와 넣은 글자를 더해 센다. 한 글자를 고치면 둘이다(docs/04 "예매자에게 알리기"). */
final class EditedCharacters {

    private EditedCharacters() {
    }

    /**
     * 바뀐 글자가 limit자를 넘는지. 글이 길어도 넘는 순간 멈춘다(Myers의 차이 찾기 — 바꾼 수마다 가장 멀리 간 자리만 갖는다).
     *
     * @param limit 0 이상
     */
    static boolean exceed(String before, String after, int limit) {
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(after, "after");
        int[] from = before.codePoints().toArray();
        int[] to = after.codePoints().toArray();
        if (Math.abs(from.length - to.length) > limit) {
            return true;
        }
        int center = limit + 1;
        int[] reached = new int[2 * limit + 3];
        for (int edits = 0; edits <= limit; edits++) {
            for (int diagonal = -edits; diagonal <= edits; diagonal += 2) {
                boolean inserts = diagonal == -edits
                        || diagonal != edits && reached[center + diagonal - 1] < reached[center + diagonal + 1];
                int x = inserts ? reached[center + diagonal + 1] : reached[center + diagonal - 1] + 1;
                int y = x - diagonal;
                while (x < from.length && y < to.length && from[x] == to[y]) {
                    x++;
                    y++;
                }
                reached[center + diagonal] = x;
                if (x >= from.length && y >= to.length) {
                    return false;
                }
            }
        }
        return true;
    }
}
