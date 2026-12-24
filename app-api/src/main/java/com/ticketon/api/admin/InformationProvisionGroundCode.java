package com.ticketon.api.admin;

import com.ticketon.domain.organizer.InformationProvisionGround;
import io.swagger.v3.oas.annotations.media.Schema;

/** 비사업자 주최자 정보를 주는 근거. */
@Schema(description = "OFFICIAL_REQUEST 분쟁조정기구·법원의 요청, ORGANIZER_CONSENT 주최자 동의")
public enum InformationProvisionGroundCode {
    OFFICIAL_REQUEST, ORGANIZER_CONSENT;

    InformationProvisionGround toGround() {
        return switch (this) {
            case OFFICIAL_REQUEST -> InformationProvisionGround.OFFICIAL_REQUEST;
            case ORGANIZER_CONSENT -> InformationProvisionGround.ORGANIZER_CONSENT;
        };
    }

    static InformationProvisionGroundCode from(InformationProvisionGround ground) {
        return switch (ground) {
            case OFFICIAL_REQUEST -> OFFICIAL_REQUEST;
            case ORGANIZER_CONSENT -> ORGANIZER_CONSENT;
        };
    }
}
