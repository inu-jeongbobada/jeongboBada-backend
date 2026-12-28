package com.inu.jeongbobada.domain.user.repository;

import com.inu.jeongbobada.domain.user.dto.AdminUserRow;
import com.inu.jeongbobada.domain.user.entity.User;
import com.inu.jeongbobada.domain.user.entity.VerificationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByStudentId(String studentId);

    // 로그인 실패 횟수를 동시 요청에서도 빠뜨리지 않으려고 행을 잠근다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.studentId = :studentId")
    Optional<User> findByStudentIdForUpdate(@Param("studentId") String studentId);

    // 관리자 승인·거절이 동시에 들어와도 한 번만 처리되도록 행을 잠근다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.userId = :userId")
    Optional<User> findByIdForUpdate(@Param("userId") Long userId);

    Optional<User> findByNickname(String nickname);
    Optional<User> findByEmail(String email);

    // 승인 대기 목록: 먼저 신청한 순 (#142). 재제출하면 그 시각 기준이라 뒤로 간다.
    // 신청 시각 컬럼 전에 가입한 계정은 null이라 가입일로 대신한다
    @Query("""
        select u from User u
        where u.verificationStatus = com.inu.jeongbobada.domain.user.entity.VerificationStatus.PENDING
        order by coalesce(u.verificationRequestedAt, u.createdAt) asc
        """)
    List<User> findPendingVerifications();

    // 승인·반려 목록: 최근 처리한 순. 검토 없이 승인 상태인 기존 계정(처리 시각 null)은 빼서 관리자가 처리한 건만 보여준다
    @Query("""
        select u from User u
        where u.verificationStatus = :status and u.verificationProcessedAt is not null
        order by u.verificationProcessedAt desc
        """)
    List<User> findProcessedByVerificationStatus(@Param("status") VerificationStatus status);

    // 관리자 회원 목록 (#223). 학번·이메일은 응답에서 가리므로 전체가 같을 때만 찾는다.
    // 일부로 찾아지면 한 글자씩 넣어 보며 가린 값을 알아낼 수 있다.
    // status는 MemberStatus 이름이고 빈 문자열이면 전체다. 기준은 MemberStatus.of와 같아야 한다
    @Query(value = """
        select new com.inu.jeongbobada.domain.user.dto.AdminUserRow(
            u,
            (select count(r) from CourseReview r where r.user = u),
            (select count(m) from Material m where m.user = u))
        from User u
        where (:keyword = ''
               or lower(u.nickname) like lower(concat('%', :keyword, '%')) escape '\\'
               or u.studentId = :keyword
               or u.email = :email)
          and (:status = ''
               or (:status = 'PENDING' and u.verificationStatus = PENDING)
               or (:status = 'REJECTED' and u.verificationStatus = REJECTED)
               or (:status = 'LOCKED' and u.verificationStatus = APPROVED and u.loginLockedUntil > :now)
               or (:status = 'ACTIVE' and u.verificationStatus = APPROVED
                   and (u.loginLockedUntil is null or u.loginLockedUntil <= :now)))
        order by u.createdAt desc, u.userId desc
        """,
        countQuery = """
        select count(u) from User u
        where (:keyword = ''
               or lower(u.nickname) like lower(concat('%', :keyword, '%')) escape '\\'
               or u.studentId = :keyword
               or u.email = :email)
          and (:status = ''
               or (:status = 'PENDING' and u.verificationStatus = PENDING)
               or (:status = 'REJECTED' and u.verificationStatus = REJECTED)
               or (:status = 'LOCKED' and u.verificationStatus = APPROVED and u.loginLockedUntil > :now)
               or (:status = 'ACTIVE' and u.verificationStatus = APPROVED
                   and (u.loginLockedUntil is null or u.loginLockedUntil <= :now)))
        """)
    Page<AdminUserRow> searchForAdmin(
        @Param("keyword") String keyword,
        @Param("email") String email,
        @Param("status") String status,
        @Param("now") LocalDateTime now,
        Pageable pageable
    );

    @Query("""
        select new com.inu.jeongbobada.domain.user.dto.AdminUserRow(
            u,
            (select count(r) from CourseReview r where r.user = u),
            (select count(m) from Material m where m.user = u))
        from User u
        where u.userId = :userId
        """)
    Optional<AdminUserRow> findForAdmin(@Param("userId") Long userId);

    boolean existsByStudentId(String studentId);
    boolean existsByNickname(String nickname);
}
