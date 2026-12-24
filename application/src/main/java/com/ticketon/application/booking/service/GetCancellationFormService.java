package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.CancellationFormResult.BookingChoices;
import com.ticketon.application.booking.port.in.CancellationFormResult;
import com.ticketon.application.booking.port.in.GetCancellationFormQuery;
import com.ticketon.application.booking.port.in.GetCancellationFormUseCase;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.service.CancellationChoice.CancellationTime;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

/** 취소 화면을 채운다. 잠그지 않는다 — 취소할 때 다시 계산한다. */
@Service
public class GetCancellationFormService implements GetCancellationFormUseCase {

    private final EventForSaleReader eventForSaleReader;
    private final BookingRepository bookingRepository;
    private final CancellationChoicesReader choicesReader;
    private final Clock clock;

    GetCancellationFormService(EventForSaleReader eventForSaleReader, BookingRepository bookingRepository,
            CancellationChoicesReader choicesReader, Clock clock) {
        this.eventForSaleReader = eventForSaleReader;
        this.bookingRepository = bookingRepository;
        this.choicesReader = choicesReader;
        this.clock = clock;
    }

    @Override
    public CancellationFormResult get(GetCancellationFormQuery query) {
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(query.publicAddress()));
        Instant now = clock.instant();
        List<BookingChoices> bookings = bookingRepository.findPaidIds(texts.sale().eventId(), query.account().id()).stream()
                .map(bookingId -> choicesReader.read(texts, bookingRepository.findById(bookingId).orElseThrow(), CancellationTime.at(now)))
                .filter(booking -> !booking.choices().isEmpty())
                .toList();
        if (bookings.isEmpty()) {
            throw new NotFoundException(BookingErrorCode.BOOKING_NOT_FOUND,
                    "취소할 티켓 없음: 행사 " + texts.sale().eventId() + ", 계정 " + query.account().id());
        }
        return new CancellationFormResult(BookingNoticeText.eventTitleOf(texts.sale()), bookings);
    }
}
