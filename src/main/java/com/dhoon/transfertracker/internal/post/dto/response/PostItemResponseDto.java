package com.dhoon.transfertracker.internal.post.dto.response;

import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.domain.PostPlayer;
import com.dhoon.transfertracker.internal.post.domain.PostTeam;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class PostItemResponseDto {

    private Long postId;
    private String externalPostId;
    private String content;
    private PostJournalist journalist;
    private LocalDateTime contentCreatedAt;
    private boolean isRelateTransfer;

    private Long teamId;
    private String teamName;

    private Long playerId;
    private String playerName;

    private PostTransferPreview transferPreview;
    private String newsType;
    private java.util.List<PostTransferPreview> transferContexts;

    public PostItemResponseDto withNewsAnalysis(Post post, java.util.List<PostTransferPreview> contexts) {
        this.newsType = post.getNewsType() == null ? null : post.getNewsType().name();
        this.transferContexts = PostTransferPreview.preserveLegacy(contexts, transferPreview);
        return this;
    }

    public PostItemResponseDto withTransferPreview(PostTransferPreview preview) {
        this.transferPreview = preview;
        return this;
    }

    public static PostItemResponseDto createPost(Post post) {
        return new PostItemResponseDto(
                post.getId(),
                post.getExternalPostId(),
                post.getContent(),
                post.getJournalist(),
                post.getContentCreatedAt(),
                post.isTransferRelated(),
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    public static PostItemResponseDto createTeamPost(PostTeam postTeam) {
        Post post = postTeam.getPost();
        return new PostItemResponseDto(
                post.getId(),
                post.getExternalPostId(),
                post.getContent(),
                post.getJournalist(),
                post.getContentCreatedAt(),
                post.isTransferRelated(),
                postTeam.getTeam().getId(),
                postTeam.getTeam().getDisplayName(),
                null,
                null,
                null,
                null,
                null
        );
    }


    public static PostItemResponseDto createFaPlayer(PostPlayer postPlayer) {
        Post post = postPlayer.getPost();

        return new PostItemResponseDto(
                post.getId(),
                post.getExternalPostId(),
                post.getContent(),
                post.getJournalist(),
                post.getContentCreatedAt(),
                post.isTransferRelated(),
                null,
                null,
                postPlayer.getPlayer().getId(),
                postPlayer.getPlayer().getDisplayName(),
                null,
                null,
                null
        );

    }

    public static PostItemResponseDto createTeamPlayer(PostPlayer postPlayer, TeamPlayer teamPlayer) {
        Post post = postPlayer.getPost();

        return new PostItemResponseDto(
                post.getId(),
                post.getExternalPostId(),
                post.getContent(),
                post.getJournalist(),
                post.getContentCreatedAt(),
                post.isTransferRelated(),

                teamPlayer.getTeam().getId(),
                teamPlayer.getTeam().getDisplayName(),

                postPlayer.getPlayer().getId(),
                postPlayer.getPlayer().getDisplayName(),
                null,
                null,
                null
        );
    }

}
