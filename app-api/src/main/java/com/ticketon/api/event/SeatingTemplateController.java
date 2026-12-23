package com.ticketon.api.event;

import com.ticketon.application.event.port.in.GetSeatingTemplatesUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 좌석 템플릿 목록 — 위저드 3단계에서 고른다(docs/02 "템플릿 우선"). 행사에 얹는 것은 {@link EventFloorPlanController}가 한다. */
@RestController
@RequestMapping("/api/organizer/seating-templates")
@Tag(name = "행사 도면 — 배치도")
public class SeatingTemplateController {

    private final GetSeatingTemplatesUseCase getSeatingTemplatesUseCase;

    public SeatingTemplateController(GetSeatingTemplatesUseCase getSeatingTemplatesUseCase) {
        this.getSeatingTemplatesUseCase = getSeatingTemplatesUseCase;
    }

    @Operation(summary = "좌석 템플릿 목록", description = "소극장형 100석 · 블랙박스형 150석 · 강당형 300석 · 대학 소공연장 500석 · 빈 캔버스. 이름 · 좌석 수와 "
            + "얹는 블록의 모양을 돌려준다. 로그인한 운영진이면 누구나 본다.")
    @GetMapping
    public List<SeatingTemplateResponse> get() {
        return getSeatingTemplatesUseCase.get().stream().map(SeatingTemplateResponse::from).toList();
    }
}
