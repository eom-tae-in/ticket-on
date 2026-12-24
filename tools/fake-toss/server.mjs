// 가짜 결제 서버 — 토스 테스트 키 없이 결제 흐름을 로컬에서 끝까지 볼 때만 쓴다. 쓰는 법은 README.md.
// 승인 · 취소 · 조회 API와 결제창(SDK 스크립트, 창 화면)을 토스와 같은 모양으로 흉내 낸다. 기억은 메모리에만 있고 끄면 사라진다.
import { randomUUID } from "node:crypto";
import { createServer } from "node:http";

const PORT = Number(process.env.FAKE_TOSS_PORT ?? 4100);
/** 넣으면 결제 상태가 바뀔 때 이 주소로 웹훅을 보낸다. */
const WEBHOOK_URL = process.env.FAKE_TOSS_WEBHOOK_URL ?? "";

/** 결제창에서 고른 승인 결과. */
const OUTCOMES = {
  approve: "승인",
  reject: "카드 한도 초과로 거절",
  silent: "승인되지만 응답이 없음",
  silentReject: "승인되지 않고 응답도 없음",
};

const payments = new Map(); // 결제 열쇠 → 결제
const cancelReplies = new Map(); // 멱등 키 → 취소 응답

const view = ({ outcome: _outcome, ...payment }) => payment;
const byOrder = (orderId) => [...payments.values()].filter((payment) => payment.orderId === orderId).at(-1);

function sendJson(response, status, body) {
  response.writeHead(status, { "Content-Type": "application/json; charset=utf-8" });
  response.end(JSON.stringify(body));
}

const refuse = (response, status, code, message) => sendJson(response, status, { code, message });

async function readBody(request) {
  const chunks = [];
  for await (const chunk of request) chunks.push(chunk);
  return Buffer.concat(chunks).toString("utf8");
}

function notify(payment) {
  if (!WEBHOOK_URL) return;
  fetch(WEBHOOK_URL, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ eventType: "PAYMENT_STATUS_CHANGED", createdAt: new Date().toISOString(), data: view(payment) }),
  }).then(
    (reply) => console.log(`웹훅 ${payment.orderId} ${payment.status} → ${reply.status}`),
    (error) => console.log(`웹훅 실패 ${payment.orderId}: ${error.message}`),
  );
}

function confirm(response, { paymentKey, orderId, amount }) {
  const payment = payments.get(paymentKey);
  if (!payment || payment.orderId !== orderId) {
    return refuse(response, 404, "NOT_FOUND_PAYMENT", "존재하지 않는 결제 정보 입니다.");
  }
  if (payment.totalAmount !== amount) {
    return refuse(response, 400, "INVALID_REQUEST", "잘못된 요청입니다.");
  }
  if (payment.status !== "IN_PROGRESS") {
    return refuse(response, 400, "ALREADY_PROCESSED_PAYMENT", "이미 처리된 결제 입니다.");
  }
  const rejected = payment.outcome === "reject" || payment.outcome === "silentReject";
  payment.status = rejected ? "ABORTED" : "DONE";
  notify(payment);
  if (payment.outcome === "silent" || payment.outcome === "silentReject") {
    return response.destroy();
  }
  if (rejected) {
    return refuse(response, 403, "EXCEED_MAX_AMOUNT", "거래금액 한도를 초과했습니다.");
  }
  return sendJson(response, 200, view(payment));
}

function cancel(response, paymentKey, idempotencyKey, { cancelReason, cancelAmount }) {
  if (idempotencyKey && cancelReplies.has(idempotencyKey)) {
    return sendJson(response, 200, cancelReplies.get(idempotencyKey));
  }
  const payment = payments.get(paymentKey);
  if (!payment) return refuse(response, 404, "NOT_FOUND_PAYMENT", "존재하지 않는 결제 정보 입니다.");
  if (payment.status === "CANCELED") {
    return refuse(response, 400, "ALREADY_CANCELED_PAYMENT", "이미 취소된 결제 입니다.");
  }
  const amount = cancelAmount ?? payment.balanceAmount;
  if (!["DONE", "PARTIAL_CANCELED"].includes(payment.status) || amount > payment.balanceAmount) {
    return refuse(response, 403, "NOT_CANCELABLE_AMOUNT", "취소 할 수 없는 금액 입니다.");
  }
  payment.balanceAmount -= amount;
  payment.status = payment.balanceAmount === 0 ? "CANCELED" : "PARTIAL_CANCELED";
  payment.cancels = [...payment.cancels, { cancelAmount: amount, cancelReason, canceledAt: new Date().toISOString() }];
  if (idempotencyKey) cancelReplies.set(idempotencyKey, structuredClone(view(payment)));
  notify(payment);
  return sendJson(response, 200, view(payment));
}

/** 결제창 SDK(v2) 흉내 — requestPayment를 부르면 이 서버의 창 화면으로 옮겨 간다. */
const SDK = (origin) => `
window.TossPayments = function (clientKey) {
  return {
    payment: function (options) {
      return {
        requestPayment: function (request) {
          var query = new URLSearchParams({
            orderId: request.orderId, orderName: request.orderName, amount: request.amount.value,
            successUrl: request.successUrl, failUrl: request.failUrl
          });
          window.location.href = ${JSON.stringify(origin)} + "/window?" + query;
          return new Promise(function () {});
        }
      };
    }
  };
};
`;

const escapeHtml = (text) =>
  String(text).replace(/[&<>"']/g, (character) => `&#${character.charCodeAt(0)};`);

function windowPage(query) {
  const hidden = [...query].map(([name, value]) => `<input type="hidden" name="${escapeHtml(name)}" value="${escapeHtml(value)}">`).join("");
  const button = (value, label) => `<button name="choice" value="${value}">${label}</button>`;
  return `<!doctype html><html lang="ko"><meta charset="utf-8"><meta name="viewport" content="width=device-width">
<title>가짜 결제창</title>
<style>body{font:16px sans-serif;max-width:360px;margin:40px auto;padding:0 16px}button{display:block;width:100%;min-height:48px;margin:8px 0;font:inherit}</style>
<h1>가짜 결제창</h1><p>${escapeHtml(query.get("orderName"))}<br><b>${Number(query.get("amount")).toLocaleString("ko-KR")}원</b></p>
<form method="post" action="/window">${hidden}
${Object.entries(OUTCOMES).map(([value, label]) => button(value, label)).join("")}
${button("authFail", "카드 인증 실패")}${button("close", "창 닫기")}</form></html>`;
}

function leaveWindow(response, form) {
  const choice = form.get("choice");
  const orderId = form.get("orderId");
  const redirect = (address, query) => {
    const target = new URL(address);
    for (const [name, value] of Object.entries(query)) target.searchParams.set(name, value);
    response.writeHead(303, { Location: target.toString() });
    response.end();
  };
  if (choice === "close") {
    return redirect(form.get("failUrl"), { code: "PAY_PROCESS_CANCELED", message: "사용자에 의해 결제가 취소되었습니다." });
  }
  if (choice === "authFail") {
    return redirect(form.get("failUrl"), { code: "PAY_PROCESS_ABORTED", message: "결제 진행 중 승인에 실패하여 결제가 중단되었습니다.", orderId });
  }
  const amount = Number(form.get("amount"));
  const paymentKey = `fake_${randomUUID()}`;
  payments.set(paymentKey, {
    paymentKey,
    orderId,
    orderName: form.get("orderName"),
    status: "IN_PROGRESS",
    totalAmount: amount,
    balanceAmount: amount,
    cancels: [],
    outcome: choice in OUTCOMES ? choice : "approve",
  });
  return redirect(form.get("successUrl"), { paymentType: "NORMAL", orderId, paymentKey, amount });
}

createServer(async (request, response) => {
  const url = new URL(request.url, `http://${request.headers.host}`);
  const route = `${request.method} ${url.pathname}`;
  console.log(route);
  try {
    if (route === "GET /v2/standard") {
      response.writeHead(200, { "Content-Type": "text/javascript; charset=utf-8" });
      return response.end(SDK(url.origin));
    }
    if (route === "GET /window") {
      response.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
      return response.end(windowPage(url.searchParams));
    }
    if (route === "POST /window") return leaveWindow(response, new URLSearchParams(await readBody(request)));
    if (route === "POST /v1/payments/confirm") return confirm(response, JSON.parse(await readBody(request)));
    const cancelled = route.match(/^POST \/v1\/payments\/([^/]+)\/cancel$/);
    if (cancelled) {
      return cancel(response, decodeURIComponent(cancelled[1]), request.headers["idempotency-key"], JSON.parse(await readBody(request)));
    }
    const order = route.match(/^GET \/v1\/payments\/orders\/([^/]+)$/);
    if (order) {
      const payment = byOrder(decodeURIComponent(order[1]));
      return payment
        ? sendJson(response, 200, view(payment))
        : refuse(response, 404, "NOT_FOUND_PAYMENT", "존재하지 않는 결제 정보 입니다.");
    }
    return refuse(response, 404, "NOT_FOUND", "없는 주소입니다.");
  } catch (error) {
    console.error(error);
    return refuse(response, 400, "INVALID_REQUEST", "잘못된 요청입니다.");
  }
}).listen(PORT, "127.0.0.1", () => console.log(`가짜 결제 서버: http://localhost:${PORT}`));
