-- BIZ-3: 다좌석·왕복 부분 취소 및 결제 환불 정합성 지원을 위한 스키마 확장 (여러 번 실행해도 안전)

-- 1. payment: 누적 환불 금액 컬럼 추가
ALTER TABLE payment ADD COLUMN IF NOT EXISTS refunded_amount INTEGER NOT NULL DEFAULT 0;

-- 2. reservation: 다좌석/왕복 예약이 모두 동일 결제(payment)를 참조하도록 payment_seq 추가
ALTER TABLE reservation ADD COLUMN IF NOT EXISTS payment_seq BIGINT;

-- 기존 데이터 백필: payment.reservation_seq 가 가리키던 예약에 payment_seq 연결
UPDATE reservation r
SET payment_seq = p.payment_seq
FROM payment p
WHERE r.reservation_seq = p.reservation_seq
  AND r.payment_seq IS NULL;

CREATE INDEX IF NOT EXISTS idx_reservation_payment_seq
    ON reservation (payment_seq);
