package com.nova.base;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nova.base.domain.auth.entity.RefreshToken;
import com.nova.base.domain.auth.repository.RefreshTokenRepository;
import com.nova.base.domain.member.entity.Member;
import com.nova.base.domain.member.repository.MemberRepository;
import com.nova.base.domain.member.repository.MemberSearchCondition;
import com.nova.base.domain.member.type.Gender;
import com.nova.base.domain.member.type.MemberStatus;
import com.nova.base.support.MySqlTestcontainersConfig;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * 실제 MySQL(Testcontainers) 로 Flyway SQL 과 JPA 매핑을 검증한다.
 * <p>
 * Docker 가 없는 환경에서는 자동으로 건너뛴다(skip). CI(GitHub Actions)에서는 항상 실행된다.
 */
@SpringBootTest
@Transactional
@Testcontainers(disabledWithoutDocker = true)
@Import(MySqlTestcontainersConfig.class)
class MySqlIntegrationTest {

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    @Test
    @DisplayName("MySQL 에서 실행 중이고 Flyway 마이그레이션이 모두 성공한다")
    void flywayMigrationsSucceedOnMySql() {
        String product = jdbcTemplate.queryForObject("select version()", String.class);
        assertThat(product).startsWith("8.4");

        List<String> versions = jdbcTemplate.queryForList(
                "select version from flyway_schema_history where success = 1 and version is not null order by installed_rank",
                String.class);
        assertThat(versions).contains("1", "2");
    }

    @Test
    @DisplayName("회원 저장·UUID 조회·검색이 MySQL 에서 동작한다")
    void memberCrudOnMySql() {
        Member saved = memberRepository.saveAndFlush(member("mysql@nova.com"));

        assertThat(memberRepository.findByUuid(saved.getUuid())).isPresent();
        assertThat(memberRepository.search(
                        new MemberSearchCondition("mysql", MemberStatus.ACTIVE, null, Gender.MALE),
                        PageRequest.of(0, 10, Sort.by("email"))))
                .extracting(Member::getEmail)
                .containsExactly("mysql@nova.com");

        String storedUuid =
                jdbcTemplate.queryForObject("select uuid from member where id = ?", String.class, saved.getId());
        assertThat(storedUuid).isEqualTo(saved.getUuid().toString());
    }

    @Test
    @DisplayName("이메일 중복은 DB 유니크 제약으로 막힌다")
    void duplicateEmailRejected() {
        memberRepository.saveAndFlush(member("dup@nova.com"));

        assertThatThrownBy(() -> memberRepository.saveAndFlush(member("dup@nova.com")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("회원을 지우면 Refresh Token 도 함께 지워진다 (ON DELETE CASCADE)")
    void refreshTokenCascadeDelete() {
        Member saved = memberRepository.saveAndFlush(member("cascade@nova.com"));
        refreshTokenRepository.saveAndFlush(new RefreshToken(
                saved.getId(), "a".repeat(64), LocalDateTime.now().plusDays(1)));

        jdbcTemplate.update("delete from member where id = ?", saved.getId());

        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from refresh_token where member_id = ?", Integer.class, saved.getId());
        assertThat(count).isZero();
    }

    @Test
    @DisplayName("Soft Delete: 행은 남고 deleted_at 이 기록되며, JPA 조회에서는 빠진다")
    void softDeleteOnMySql() {
        Member saved = memberRepository.saveAndFlush(member("soft@nova.com"));

        memberRepository.delete(saved);
        memberRepository.flush();

        assertThat(memberRepository.findByUuid(saved.getUuid())).isEmpty();
        assertThat(memberRepository.existsByEmail("soft@nova.com")).isFalse();
        Integer deleted = jdbcTemplate.queryForObject(
                "select count(*) from member where id = ? and deleted_at is not null", Integer.class, saved.getId());
        assertThat(deleted).isEqualTo(1);
    }

    private Member member(String email) {
        return Member.builder()
                .email(email)
                .password("{noop}password")
                .name("홍길동")
                .gender(Gender.MALE)
                .build();
    }
}
