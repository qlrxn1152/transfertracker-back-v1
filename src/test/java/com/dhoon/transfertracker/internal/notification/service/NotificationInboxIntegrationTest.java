package com.dhoon.transfertracker.internal.notification.service;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.internal.member.domain.Member;
import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static com.dhoon.transfertracker.internal.notification.service.NotificationInboxService.*;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(NotificationInboxService.class)
class NotificationInboxIntegrationTest {
    @Container static MySQLContainer mysql = new MySQLContainer("mysql:8.4");
    @DynamicPropertySource static void configure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }
    @Autowired NotificationInboxService inbox;
    @Autowired MemberRepository members;
    @Autowired PostRepository posts;

    @Test
    void duplicateDeliveryPreservesOriginalMessageAndReadState() {
        Long member = member();
        Long post = post();
        inbox.save(post, List.of(new Recipient(member, Type.TEAM, "original")));
        var item = inbox.list(member, null, false).notifications().getFirst();
        inbox.read(member, item.id());
        var readAt = inbox.list(member, null, false).notifications().getFirst().readAt();
        inbox.save(post, List.of(new Recipient(member, Type.PLAYER, "duplicate")));
        var rows = inbox.list(member, null, false).notifications();
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().message()).isEqualTo("original");
        assertThat(rows.getFirst().readAt()).isEqualTo(readAt).isNotNull();
        assertThat(inbox.unreadCount(member).count()).isZero();
    }

    @Test
    void memberIsolationAndReadAll() {
        Long a = member(), b = member(), post = post();
        inbox.save(post, List.of(new Recipient(a, Type.TEAM, "a"), new Recipient(b, Type.PLAYER, "b")));
        Long id = inbox.list(a, null, false).notifications().getFirst().id();
        assertThatThrownBy(() -> inbox.read(b, id)).isInstanceOf(ResponseStatusException.class);
        inbox.readAll(a);
        assertThat(inbox.list(a, null, true).notifications()).isEmpty();
        assertThat(inbox.unreadCount(b).count()).isEqualTo(1);
        inbox.read(a, id);
    }

    @Test
    void cursorDoesNotRepeatItemsWhenNewNotificationArrives() {
        Long member = member();
        for (int i = 0; i < 31; i++) inbox.save(post(), List.of(new Recipient(member, Type.JOURNALIST, "news")));
        var first = inbox.list(member, null, false);
        assertThat(first.notifications()).hasSize(30);
        assertThat(first.hasNext()).isTrue();
        inbox.save(post(), List.of(new Recipient(member, Type.TEAM, "new")));
        var next = inbox.list(member, first.nextCursor(), false);
        assertThat(next.notifications()).hasSize(1);
        assertThat(next.notifications().getFirst().id()).isLessThan(first.nextCursor());
        assertThat(next.hasNext()).isFalse();
    }

    private Long member() {
        return members.saveAndFlush(Member.signUp("inbox-" + UUID.randomUUID(), "encoded")).getId();
    }
    private Long post() {
        return posts.saveAndFlush(Post.createPost(PostJournalist.FABRIZIO_ROMANO, "news", UUID.randomUUID().toString(), false)).getId();
    }
}
