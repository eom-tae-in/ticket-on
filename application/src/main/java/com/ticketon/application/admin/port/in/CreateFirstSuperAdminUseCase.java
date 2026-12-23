package com.ticketon.application.admin.port.in;

/**
 * 맨 처음 최고 관리자 만들기 — 들어오는 포트. 서버가 뜰 때 부른다(docs/01 "맨 처음 최고 관리자는 서버 설정으로 만듭니다").
 * <p>
 * 최고 관리자가 한 명도 없을 때만 만든다. 이미 있으면 서버 설정을 무시하므로 몇 번을 다시 띄워도 한 번만 만들고, 만든 뒤 화면에서 바꾼 것을 덮지
 * 않는다. 그다음부터는 최고 관리자가 화면에서 발급한다({@link IssueAdminAccountUseCase}).
 */
public interface CreateFirstSuperAdminUseCase {

    /**
     * @throws IllegalArgumentException 만들어야 하는데 이메일이나 비밀번호가 비었거나 형식에 맞지 않으면
     */
    CreateFirstSuperAdminResult createIfAbsent(CreateFirstSuperAdminCommand command);
}
