package com.ticketon.application.admin.port.in;

import com.ticketon.application.admin.query.OrganizerDossier;

/**
 * 관리자 주최자 상세.
 *
 * @param logoUrl 로고 주소. 없으면 null
 */
public record OrganizerDossierResult(OrganizerDossier dossier, String logoUrl) {
}
