package com.dhoon.transfertracker.internal.core.sync.controller;

import com.dhoon.transfertracker.internal.core.sync.service.CorePostSyncOrchestrationService;
import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CorePostSyncController.class)
@AutoConfigureMockMvc(addFilters = false)
class CorePostSyncControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MemberRepository memberRepository;

    @MockitoBean
    private CorePostSyncOrchestrationService orchestrationService;

    private static final String BASE_URL = "/api/admin/sync/core-post";


    @ParameterizedTest
    @EnumSource(PostJournalist.class)
    @DisplayName("유효한 기자의 게시물 동기화를 요청하면 204를 반환한다")
    void syncPosts(PostJournalist journalist) throws Exception {
        // when & then
        mockMvc.perform(
                        post(BASE_URL + "/{journalist}",
                                journalist.name())
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(orchestrationService, times(1))
                .syncPost(journalist);

        verifyNoMoreInteractions(orchestrationService);
    }


    @Test
    @DisplayName("존재하지 않는 기자의 동기화를 요청하면 400을 반환한다")
    void syncPostsWithInvalidJournalist() throws Exception {
        // when & then
        mockMvc.perform(
                        post(BASE_URL + "/{journalist}",
                                "INVALID_JOURNALIST")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(orchestrationService);
    }


    @Test
    @DisplayName("기자 이름을 소문자로 요청하면 400을 반환한다")
    void syncPostsWithLowerCaseJournalist() throws Exception {
        // when & then
        mockMvc.perform(
                        post(BASE_URL + "/{journalist}",
                                "fabrizio_romano")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(orchestrationService);
    }


    @Test
    @DisplayName("기자 이름 없이 동기화를 요청하면 404를 반환한다")
    void syncPostsWithoutJournalist() throws Exception {
        // when & then
        mockMvc.perform(post(BASE_URL))
                .andExpect(status().isNotFound());

        verifyNoInteractions(orchestrationService);
    }


    @Test
    @DisplayName("GET 방식으로 동기화를 요청하면 405를 반환한다")
    void syncPostsWithGetMethod() throws Exception {
        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/{journalist}",
                                PostJournalist.FABRIZIO_ROMANO.name())
                )
                .andExpect(status().isMethodNotAllowed());

        verifyNoInteractions(orchestrationService);
    }
}