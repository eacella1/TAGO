package com.kedu.tago.reservation;

import com.kedu.tago.common.exception.ApiException;
import com.kedu.tago.common.exception.ErrorCode;
import com.kedu.tago.payment.PaymentMapper;
import com.kedu.tago.payment.dto.PaymentDTO;
import com.kedu.tago.queue.QueuePassService;
import com.kedu.tago.reservation.dto.ReservationDTO;
import com.kedu.tago.schedule.ScheduleService;
import com.kedu.tago.schedule.dto.ScheduleResponseDTO;
import com.kedu.tago.seat.SeatEventPublisher;
import com.kedu.tago.seat.SeatMapper;
import com.kedu.tago.seat.SeatTemplateGenerator;
import com.kedu.tago.seat.hold.SeatHoldService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationPartialRefundTest {

    @Mock ReservationMapper reservationMapper;
    @Mock SeatMapper seatMapper;
    @Mock SeatEventPublisher seatEventPublisher;
    @Mock ScheduleService scheduleService;
    @Mock SeatTemplateGenerator seatTemplateGenerator;
    @Mock QueuePassService queuePassService;
    @Mock SeatHoldService seatHoldService;
    @Mock PaymentMapper paymentMapper;

    @InjectMocks
    ReservationService reservationService;

    private ReservationDTO confirmedReservation(Long resSeq, Long paymentSeq, int price) {
        return ReservationDTO.builder()
                .reservationSeq(resSeq)
                .memberId("user1")
                .scheduleSeq(100L)
                .seatSeq(500L + resSeq)
                .paymentSeq(paymentSeq)
                .carNo(1)
                .seatNo("1A")
                .status("CONFIRMED")
                .totalPrice(price)
                .build();
    }

    @Test
    void singleSeatCancel_fullRefund_updatesPaymentToCancelled() {
        ReservationDTO res = confirmedReservation(1L, 10L, 45400);
        PaymentDTO pay = PaymentDTO.builder().paymentSeq(10L).amount(45400).refundedAmount(0).status("APPROVED").build();

        when(reservationMapper.selectReservationById(1L)).thenReturn(res);
        when(reservationMapper.updateReservationStatus(1L, "CANCELLED", "USER_CANCEL")).thenReturn(1);
        when(paymentMapper.selectPaymentForUpdate(10L)).thenReturn(pay);

        reservationService.cancelReservation(1L, "user1");

        verify(seatMapper).deleteSeatBySeq(501L);
        verify(paymentMapper).updatePaymentRefund(10L, 45400, "CANCELLED");
    }

    @Test
    void multiSeatPartialCancel_firstSeat_updatesPaymentToPartialCancelled() {
        ReservationDTO res1 = confirmedReservation(1L, 10L, 45400);
        PaymentDTO pay = PaymentDTO.builder().paymentSeq(10L).amount(90800).refundedAmount(0).status("APPROVED").build();

        when(reservationMapper.selectReservationById(1L)).thenReturn(res1);
        when(reservationMapper.updateReservationStatus(1L, "CANCELLED", "USER_CANCEL")).thenReturn(1);
        when(paymentMapper.selectPaymentForUpdate(10L)).thenReturn(pay);

        reservationService.cancelReservation(1L, "user1");

        verify(paymentMapper).updatePaymentRefund(10L, 45400, "PARTIAL_CANCELLED");
    }

    @Test
    void multiSeatPartialCancel_remainingSeat_updatesPaymentToCancelled() {
        ReservationDTO res2 = confirmedReservation(2L, 10L, 45400);
        PaymentDTO pay = PaymentDTO.builder().paymentSeq(10L).amount(90800).refundedAmount(45400).status("PARTIAL_CANCELLED").build();

        when(reservationMapper.selectReservationById(2L)).thenReturn(res2);
        when(reservationMapper.updateReservationStatus(2L, "CANCELLED", "USER_CANCEL")).thenReturn(1);
        when(paymentMapper.selectPaymentForUpdate(10L)).thenReturn(pay);

        reservationService.cancelReservation(2L, "user1");

        verify(paymentMapper).updatePaymentRefund(10L, 90800, "CANCELLED");
    }

    @Test
    void cancelAfterDeparture_throwsBadRequest() {
        ReservationDTO res = confirmedReservation(1L, 10L, 45400);
        ScheduleResponseDTO departed = ScheduleResponseDTO.builder()
                .scheduleSeq(100L)
                .depPlandTime(LocalDateTime.now(ZoneId.of("Asia/Seoul")).minusMinutes(10))
                .build();

        when(reservationMapper.selectReservationById(1L)).thenReturn(res);
        when(scheduleService.getScheduleDetail(100L)).thenReturn(departed);

        assertThatThrownBy(() -> reservationService.cancelReservation(1L, "user1"))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.BAD_REQUEST);

        verify(reservationMapper, never()).updateReservationStatus(any(), any(), any());
        verify(paymentMapper, never()).updatePaymentRefund(any(), anyInt(), any());
    }
}
