package com.ticketon.application.admin.port.in;

import com.ticketon.application.admin.query.EventDirectoryFilter;
import com.ticketon.application.admin.query.EventDirectoryPage;
import com.ticketon.application.admin.query.FoundStaff;
import com.ticketon.application.admin.query.OrganizerDirectoryFilter;
import com.ticketon.application.admin.query.OrganizerDirectoryPage;
import com.ticketon.application.admin.query.OtherGenre;
import com.ticketon.domain.account.AccountRef;
import java.util.List;

/** 관리자가 주최자 · 행사 · 운영진을 찾아본다(docs/13 "플랫폼 관리자"). */
public interface BrowseDirectoryUseCase {

    /** 한 쪽에 보이는 수. */
    int PAGE_SIZE = 50;

    /** @param page 1부터 */
    OrganizerDirectoryPage organizers(AccountRef admin, OrganizerDirectoryFilter filter, String keyword, int page);

    /** @throws com.ticketon.domain.error.NotFoundException 없거나 심사 중인 주최자면(ORGANIZER_NOT_FOUND) */
    OrganizerDossierResult organizer(AccountRef admin, long organizerId);

    /** @param page 1부터 */
    EventDirectoryPage events(AccountRef admin, EventDirectoryFilter filter, String keyword, int page);

    /** @throws com.ticketon.domain.error.NotFoundException 닉네임이나 이메일 전체가 같은 운영진이 없으면(STAFF_NOT_FOUND) */
    FoundStaff staff(AccountRef admin, String nicknameOrEmail);

    List<OtherGenre> otherGenres(AccountRef admin);
}
