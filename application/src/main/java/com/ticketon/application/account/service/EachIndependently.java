package com.ticketon.application.account.service;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** 한 사람의 실패가 나머지를 막지 않게 끝까지 돌고, 실패가 있었으면 모아 던진다. 작업의 오류 기록에 남는다. */
final class EachIndependently {

    private EachIndependently() {
    }

    /** @param action 한 사람 몫. 실제로 했으면 true */
    static <T> int count(String work, List<T> targets, Predicate<T> action) {
        int done = 0;
        List<RuntimeException> failures = new ArrayList<>();
        for (T target : targets) {
            try {
                if (action.test(target)) {
                    done++;
                }
            } catch (RuntimeException failure) {
                failures.add(failure);
            }
        }
        if (!failures.isEmpty()) {
            IllegalStateException all = new IllegalStateException(
                    "%s %d건을 보내지 못했습니다(보낸 것 %d건)".formatted(work, failures.size(), done), failures.getFirst());
            failures.stream().skip(1).forEach(all::addSuppressed);
            throw all;
        }
        return done;
    }
}
