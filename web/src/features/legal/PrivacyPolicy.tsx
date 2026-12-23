import { SummaryRow } from "@/shared/ui/SummaryRow";
import { BulletList, DescriptionList, LegalDocument, Section } from "./LegalDocument";

/** 개인정보처리방침 본문. 법률 검토 전의 초안이다. 보호책임자는 실제 오픈 전에 채운다 */
export function PrivacyPolicy() {
  return (
    <LegalDocument introduction="ticket-on은 예매에 꼭 필요한 개인정보만 모으고, 아래와 같이 다룹니다.">
      <Section title="1. 모으는 정보와 쓰는 곳">
        <div className="flex flex-col gap-xs">
          <h3 className="text-text-secondary">가입할 때</h3>
          <DescriptionList
            items={[
              ["항목", "이름, 생년월일, 이메일, 휴대폰 번호, 비밀번호. 카카오나 구글로 가입하면 그 계정의 식별값"],
              ["쓰는 곳", "계정 확인, 연령 확인, 공연 변경 안내, 현장 티켓 찾기, 연령대 통계"],
            ]}
          />
        </div>
        <div className="flex flex-col gap-xs">
          <h3 className="text-text-secondary">예매할 때</h3>
          <DescriptionList
            items={[
              ["항목", "예매 내역, 결제 수단과 승인 정보, 환불 내역"],
              ["쓰는 곳", "티켓 발급, 결제와 환불"],
            ]}
          />
        </div>
        <div className="flex flex-col gap-xs">
          <h3 className="text-text-secondary">주최자로 신청할 때</h3>
          <DescriptionList
            items={[
              ["항목", "이름 또는 단체명, 담당자 연락처, 사업자 정보, 정산 계좌"],
              ["쓰는 곳", "주최자 심사, 판매자 정보 표시, 정산"],
            ]}
          />
        </div>
        <div className="flex flex-col gap-xs">
          <h3 className="text-text-secondary">초대권을 받을 때</h3>
          <DescriptionList
            items={[
              ["항목", "주최자가 적은 이름과 연락처"],
              ["쓰는 곳", "초대권 보내기, 현장 티켓 찾기"],
            ]}
          />
        </div>
        <div className="flex flex-col gap-xs">
          <h3 className="text-text-secondary">서비스를 쓰는 동안</h3>
          <DescriptionList
            items={[
              ["항목", "접속 기록, 알림 발송 기록, 입장 기록"],
              ["쓰는 곳", "부정 이용 확인, 발송 확인, 중복 입장 방지"],
            ]}
          />
        </div>
        <p>신규 행사 소식은 받겠다고 한 분께만 이메일로 보냅니다. 계정 정보에서 언제든지 끌 수 있습니다.</p>
      </Section>
      <Section title="2. 보관 기간">
        <p>탈퇴하면 바로 지웁니다. 다만 아래 정보는 정해진 기간 동안 보관한 뒤 지웁니다.</p>
        <dl>
          <SummaryRow label="계약, 결제, 환불 기록">5년</SummaryRow>
          <SummaryRow label="소비자 불만과 분쟁 처리 기록">3년</SummaryRow>
          <SummaryRow label="표시·광고 기록">6개월</SummaryRow>
          <SummaryRow label="접속 기록, 알림 발송 기록">90일</SummaryRow>
          <SummaryRow label="입장 기록">행사 종료 후 30일</SummaryRow>
          <SummaryRow label="알림함">1년</SummaryRow>
        </dl>
        <p className="text-caption text-text-tertiary">
          계약, 분쟁, 광고 기록은 전자상거래 등에서의 소비자보호에 관한 법률에 따라 보관합니다.
        </p>
      </Section>
      <Section title="3. 다른 곳에 제공하는 정보">
        <p>관객의 개인정보를 주최자나 다른 회사에 제공하지 않습니다. 주최자에게는 누구인지 알 수 없는 통계만 보여 줍니다.</p>
        <p>사업자가 아닌 주최자의 이름 또는 단체명과 연락처는 주최자가 동의했거나 분쟁조정기구, 법원이 요청한 때에만 해당 관객에게 제공합니다.</p>
        <p>법에 따라 수사기관 등이 절차를 갖춰 요청하면 제공할 수 있습니다.</p>
      </Section>
      <Section title="4. 맡겨서 처리하는 일">
        <DescriptionList
          items={[
            ["토스페이먼츠", "결제와 환불 처리"],
            ["발송 업체", "문자와 이메일 보내기"],
            ["호스팅 업체", "서버와 파일 보관"],
          ]}
        />
        <p>맡긴 업체가 개인정보를 안전하게 다루는지 계약으로 정하고 살핍니다.</p>
      </Section>
      <Section title="5. 지우는 방법">
        <p>보관 기간이 끝난 정보는 지체 없이 지웁니다. 법에 따라 더 보관하는 정보는 따로 나누어 둡니다. 전자 파일은 되살릴 수 없게 지우고, 종이 문서는 분쇄하거나 태웁니다.</p>
      </Section>
      <Section title="6. 이용자의 권리">
        <BulletList
          items={[
            "계정 정보에서 내 정보를 보고 고칠 수 있습니다.",
            "개인정보의 열람, 정정, 삭제, 처리 정지를 요청하거나 동의를 거둘 수 있습니다.",
            "법정대리인이나 위임을 받은 사람도 요청할 수 있습니다.",
          ]}
        />
        <p>아래 개인정보 보호책임자에게 요청하면 10일 안에 답을 드립니다.</p>
        <p>만 14세 미만은 가입할 수 없으며, 만 14세 미만의 정보를 모은 사실을 알게 되면 바로 지웁니다.</p>
      </Section>
      <Section title="7. 쿠키">
        <p>로그인을 유지하는 데 쿠키를 씁니다. 광고에는 쓰지 않습니다. 브라우저 설정에서 쿠키를 막을 수 있지만, 막으면 로그인할 수 없습니다.</p>
      </Section>
      <Section title="8. 안전하게 지키는 방법">
        <BulletList
          items={[
            "비밀번호는 알아볼 수 없게 암호화해 저장합니다.",
            "개인정보를 주고받을 때 암호화합니다.",
            "개인정보를 볼 수 있는 사람을 최소로 줄이고 접속 기록을 남깁니다.",
          ]}
        />
      </Section>
      <Section title="9. 개인정보 보호책임자">
        <DescriptionList
          items={[
            ["이름", "준비 중"],
            ["전화번호", "준비 중"],
            ["이메일", "준비 중"],
          ]}
        />
      </Section>
      <Section title="10. 도움받을 수 있는 곳">
        <DescriptionList
          items={[
            ["개인정보 침해신고센터", "118"],
            ["개인정보 분쟁조정위원회", "1833-6972"],
            ["경찰청", "182"],
            ["중앙행정심판위원회", "110"],
          ]}
        />
      </Section>
      <Section title="11. 처리방침이 바뀔 때">
        <p>처리방침을 바꿀 때는 시행 7일 전부터 이 화면에서 알립니다. 중요한 내용이 바뀌면 이메일로도 보냅니다.</p>
      </Section>
    </LegalDocument>
  );
}
