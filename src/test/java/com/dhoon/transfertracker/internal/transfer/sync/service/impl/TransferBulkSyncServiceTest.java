package com.dhoon.transfertracker.internal.transfer.sync.service.impl;

import com.dhoon.transfertracker.internal.sync.transfer.dto.record.BulkTransferSyncResult;
import com.dhoon.transfertracker.internal.sync.transfer.service.impl.TransferBulkSyncService;
import com.dhoon.transfertracker.internal.sync.transfer.service.impl.TransferSyncOrchestrationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferBulkSyncServiceTest {

    @Mock
    private TransferSyncOrchestrationService orchService;

    @InjectMocks
    private TransferBulkSyncService bulkSyncService;

    @Test
    @DisplayName("모든 선수의 이적 정보 동기화에 성공한다")
    void syncAllPlayersSuccessfully() {
        // given
        List<Long> playerApiIds = List.of(100L, 200L, 300L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 3, 0, 0);

        assertThat(result.failedPlayerApiIds()).isEmpty();

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("선수 한 명의 이적 정보를 동기화한다")
    void syncSinglePlayer() {
        // given
        List<Long> playerApiIds = List.of(100L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 1, 1, 1, 0, 0);

        assertThat(result.failedPlayerApiIds()).isEmpty();

        verify(orchService).syncPlayerTransfers(100L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("동기화 대상 목록이 null이면 예외가 발생한다")
    void throwExceptionWhenPlayerApiIdsIsNull() {
        // when & then
        assertThatThrownBy(
                () -> bulkSyncService.syncPlayersTransfers(null)
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("playerApiIds cannot be null.");

        verifyNoInteractions(orchService);
    }

    @Test
    @DisplayName("동기화 대상이 비어 있으면 빈 결과를 반환한다")
    void returnEmptyResultWhenPlayerApiIdsIsEmpty() {
        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(List.of());

        // then
        assertResult(result, 0, 0, 0, 0, 0);

        assertThat(result.elapsedMillis()).isZero();
        assertThat(result.failedPlayerApiIds()).isEmpty();

        verifyNoInteractions(orchService);
    }

    @Test
    @DisplayName("중복된 선수 API ID는 한 번만 동기화한다")
    void syncDistinctPlayerApiIds() {
        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 100L, 300L, 200L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 5, 3, 3, 0, 2);

        assertThat(result.failedPlayerApiIds()).isEmpty();

        verify(orchService, times(1)).syncPlayerTransfers(100L);
        verify(orchService, times(1)).syncPlayerTransfers(200L);
        verify(orchService, times(1)).syncPlayerTransfers(300L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("모든 선수 API ID가 동일하면 한 번만 동기화한다")
    void syncOnlyOnceWhenAllPlayerApiIdsAreDuplicated() {
        // given
        List<Long> playerApiIds =
                List.of(100L, 100L, 100L, 100L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 4, 1, 1, 0, 3);

        assertThat(result.failedPlayerApiIds()).isEmpty();

        verify(orchService, times(1)).syncPlayerTransfers(100L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("특정 선수의 동기화가 실패해도 나머지 선수를 동기화한다")
    void continueSyncWhenOnePlayerFails() {
        // given
        List<Long> playerApiIds = List.of(100L, 200L, 300L);

        given(orchService.syncPlayerTransfers(100L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(300L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(200L))
                .willThrow(new RuntimeException("동기화 실패"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(200L);

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("모든 선수의 동기화가 실패하면 전체 실패 결과를 반환한다")
    void failAllPlayers() {
        // given
        List<Long> playerApiIds = List.of(100L, 200L, 300L);

        given(orchService.syncPlayerTransfers(anyLong()))
                .willThrow(new RuntimeException("동기화 실패"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 0, 3, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(100L, 200L, 300L);

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("첫 번째 선수의 동기화가 실패해도 이후 작업을 진행한다")
    void continueSyncWhenFirstPlayerFails() {
        // given
        List<Long> playerApiIds = List.of(100L, 200L, 300L);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(300L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(100L))
                .willThrow(new RuntimeException("첫 번째 선수 실패"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(100L);

        InOrder inOrder = inOrder(orchService);

        inOrder.verify(orchService).syncPlayerTransfers(100L);
        inOrder.verify(orchService).syncPlayerTransfers(200L);
        inOrder.verify(orchService).syncPlayerTransfers(300L);
        inOrder.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("마지막 선수의 동기화가 실패해도 이전 성공 결과를 유지한다")
    void preserveSuccessCountWhenLastPlayerFails() {
        // given
        List<Long> playerApiIds = List.of(100L, 200L, 300L);

        given(orchService.syncPlayerTransfers(100L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(300L))
                .willThrow(new RuntimeException("마지막 선수 실패"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(300L);

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("null 선수 API ID의 검증을 OrchestrationService에 위임한다")
    void delegateNullPlayerApiIdValidation() {
        // given
        List<Long> playerApiIds =
                Arrays.asList(100L, null, 200L);

        given(orchService.syncPlayerTransfers(100L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(isNull()))
                .willThrow(new IllegalArgumentException("잘못된 선수 ID"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .hasSize(1)
                .containsNull();

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(isNull());
        verify(orchService).syncPlayerTransfers(200L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("음수 선수 API ID의 검증을 OrchestrationService에 위임한다")
    void delegateNegativePlayerApiIdValidation() {
        // given
        List<Long> playerApiIds = List.of(100L, -1L, 200L);

        given(orchService.syncPlayerTransfers(100L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(-1L))
                .willThrow(new IllegalArgumentException("잘못된 선수 ID"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(-1L);

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(-1L);
        verify(orchService).syncPlayerTransfers(200L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("0인 선수 API ID의 검증을 OrchestrationService에 위임한다")
    void delegateZeroPlayerApiIdValidation() {
        // given
        List<Long> playerApiIds = List.of(100L, 0L, 200L);

        given(orchService.syncPlayerTransfers(100L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(0L))
                .willThrow(new IllegalArgumentException("잘못된 선수 ID"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(0L);

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(0L);
        verify(orchService).syncPlayerTransfers(200L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("중복 제거 이후에도 최초 입력 순서를 유지한다")
    void preserveInputOrderAfterRemovingDuplicates() {
        // given
        List<Long> playerApiIds =
                List.of(300L, 100L, 300L, 200L, 100L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 5, 3, 3, 0, 2);

        InOrder inOrder = inOrder(orchService);

        inOrder.verify(orchService).syncPlayerTransfers(300L);
        inOrder.verify(orchService).syncPlayerTransfers(100L);
        inOrder.verify(orchService).syncPlayerTransfers(200L);
        inOrder.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("중복된 선수의 동기화가 실패해도 실패 건수는 한 번만 집계한다")
    void countDuplicatedFailedPlayerOnlyOnce() {
        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 100L, 300L, 100L);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(300L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(100L))
                .willThrow(new RuntimeException("동기화 실패"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 5, 3, 2, 1, 2);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(100L);

        verify(orchService, times(1)).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);
        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("동기화 작업의 실행 시간은 0 이상이다")
    void measureElapsedTime() {
        // given
        List<Long> playerApiIds = List.of(100L, 200L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertThat(result.elapsedMillis())
                .isGreaterThanOrEqualTo(0L);
    }

    private void assertResult(
            BulkTransferSyncResult result,
            int requestedCount,
            int targetCount,
            int successCount,
            int failCount,
            int duplicateCount
    ) {
        assertThat(result).isNotNull();

        assertThat(result.requestedCount())
                .isEqualTo(requestedCount);

        assertThat(result.targetCount())
                .isEqualTo(targetCount);

        assertThat(result.successCount())
                .isEqualTo(successCount);

        assertThat(result.failCount())
                .isEqualTo(failCount);

        assertThat(result.duplicateCount())
                .isEqualTo(duplicateCount);

        assertThat(result.elapsedMillis())
                .isGreaterThanOrEqualTo(0L);

        assertThat(result.failedPlayerApiIds())
                .hasSize(failCount);

        // 요청 건수 = 실제 처리 대상 + 중복 제외 건수
        assertThat(result.requestedCount())
                .isEqualTo(
                        result.targetCount() + result.duplicateCount()
                );

        // 실제 처리 대상 = 성공 건수 + 실패 건수
        assertThat(result.targetCount())
                .isEqualTo(
                        result.successCount() + result.failCount()
                );
    }
}