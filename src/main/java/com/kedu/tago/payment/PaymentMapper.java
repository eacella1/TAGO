package com.kedu.tago.payment;

import com.kedu.tago.payment.dto.PaymentDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 결제 매퍼 */
@Mapper
public interface PaymentMapper {

    /** 결제 내역 저장 */
    int insertPayment(PaymentDTO payment);

    /** 결제 단건 잠금 조회 (부분 환불 정합성 보장) */
    PaymentDTO selectPaymentForUpdate(@Param("paymentSeq") Long paymentSeq);

    /** 레거시 예약 번호 기준 결제 잠금 조회 */
    PaymentDTO selectPaymentByReservationSeqForUpdate(@Param("reservationSeq") Long reservationSeq);

    /** 누적 환불 금액 및 결제 상태 갱신 (PARTIAL_CANCELLED / CANCELLED) */
    int updatePaymentRefund(
            @Param("paymentSeq") Long paymentSeq,
            @Param("refundedAmount") int refundedAmount,
            @Param("status") String status
    );

}
