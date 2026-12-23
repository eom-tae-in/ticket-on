package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.CanvasPointResult;
import com.ticketon.application.event.port.in.GetSeatingTemplatesUseCase;
import com.ticketon.application.event.port.in.SeatingTemplateResult;
import com.ticketon.application.event.port.in.SeatingTemplateResult.TemplateBlockResult;
import com.ticketon.domain.event.SeatingTemplate;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/** 좌석 템플릿 목록 — 코드에 둔 도메인 목록({@link SeatingTemplate})을 결과로 옮긴다. */
@Service
public class GetSeatingTemplatesService implements GetSeatingTemplatesUseCase {

    @Override
    public List<SeatingTemplateResult> get() {
        return Stream.of(SeatingTemplate.values())
                .map(template -> new SeatingTemplateResult(template, template.displayName(), template.seatCount(), template.blocks().stream()
                        .map(block -> new TemplateBlockResult(block.name().value(), block.size().rows(), block.size().columns(),
                                CanvasPointResult.of(block.position()), block.angle().degrees()))
                        .toList()))
                .toList();
    }
}
