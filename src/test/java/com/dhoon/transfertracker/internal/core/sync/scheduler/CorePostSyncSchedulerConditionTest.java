package com.dhoon.transfertracker.internal.core.sync.scheduler;

import com.dhoon.transfertracker.internal.core.sync.service.CorePostSyncOrchestrationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class CorePostSyncSchedulerConditionTest {

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner()
                    .withUserConfiguration(
                            CorePostSyncScheduler.class
                    )
                    .withBean(
                            CorePostSyncOrchestrationService.class,
                            () -> mock(CorePostSyncOrchestrationService.class)
                    );


    @Test
    @DisplayName("동기화 활성화 설정이 true이면 Scheduler Bean을 등록한다")
    void registerSchedulerWhenEnabled() {
        // given & when
        contextRunner
                .withPropertyValues(
                        "app.core-post.sync.enabled=true"
                )
                .run(context -> {
                    // then
                    assertThat(context)
                            .hasNotFailed();

                    assertThat(context)
                            .hasSingleBean(CorePostSyncScheduler.class);

                    verifyNoInteractions(
                            context.getBean(
                                    CorePostSyncOrchestrationService.class
                            )
                    );
                });
    }


    @Test
    @DisplayName("동기화 활성화 설정이 false이면 Scheduler Bean을 등록하지 않는다")
    void notRegisterSchedulerWhenDisabled() {
        // given & when
        contextRunner
                .withPropertyValues(
                        "app.core-post.sync.enabled=false"
                )
                .run(context -> {
                    // then
                    assertThat(context)
                            .hasNotFailed();

                    assertThat(context)
                            .doesNotHaveBean(CorePostSyncScheduler.class);
                });
    }


    @Test
    @DisplayName("동기화 활성화 설정이 존재하지 않으면 Scheduler Bean을 등록하지 않는다")
    void notRegisterSchedulerWhenPropertyMissing() {
        // when
        contextRunner.run(context -> {
            // then
            assertThat(context)
                    .hasNotFailed();

            assertThat(context)
                    .doesNotHaveBean(CorePostSyncScheduler.class);
        });
    }
}