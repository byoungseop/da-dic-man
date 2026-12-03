package dadic.user.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.user.row.UserRow;

@Mapper
public interface UserMapper {

    UserRow findById(@Param("userId") String userId);

    UserRow findByNo(@Param("userNo") Long userNo);

    UserRow lockByNo(@Param("userNo") Long userNo);

    /** 실패 횟수를 1 늘리고 한도에 이르면 잠근다. 잠기지 않은 계정만 */
    int increaseFail(@Param("userNo") Long userNo, @Param("limit") int limit);

    int resetFailAndLogin(@Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    String findRejectReason(@Param("userNo") Long userNo);

    int insertUser(UserRow user);

    int deleteUser(@Param("userNo") Long userNo);

    int activate(@Param("userNo") Long userNo, @Param("modUserNo") Long modUserNo, @Param("now") LocalDateTime now);

    int reject(@Param("userNo") Long userNo, @Param("modUserNo") Long modUserNo, @Param("now") LocalDateTime now);

    int changePassword(@Param("userNo") Long userNo, @Param("hash") String hash, @Param("now") LocalDateTime now);

    int resetPassword(@Param("userNo") Long userNo, @Param("hash") String hash, @Param("now") LocalDateTime now);

    int countAdminBelon();

    int countUsableAdmin();

    UserRow findAdminAccount(@Param("userId") String userId);

    int insertProcHist(@Param("userNo") Long userNo, @Param("procKindCd") String procKindCd,
            @Param("procUserNo") Long procUserNo, @Param("procDttm") LocalDateTime procDttm);

    /** name은 LIKE용으로 이스케이프한 값. scopeCoId가 있으면 그 회사의 USER 소속이 있는 사용자만 */
    List<UserRow> search(@Param("selfNo") Long selfNo, @Param("scopeCoId") String scopeCoId, @Param("name") String name,
            @Param("coId") String coId, @Param("roleCd") String roleCd, @Param("idleBefore") LocalDateTime idleBefore,
            @Param("limit") int limit, @Param("offset") int offset);

    int count(@Param("selfNo") Long selfNo, @Param("scopeCoId") String scopeCoId, @Param("name") String name,
            @Param("coId") String coId, @Param("roleCd") String roleCd, @Param("idleBefore") LocalDateTime idleBefore);

    int unlock(@Param("userNo") Long userNo, @Param("modUserNo") Long modUserNo, @Param("now") LocalDateTime now);

    /** 임시 비밀번호를 저장한다. 다음 로그인에서 비밀번호를 바꿔야 한다 */
    int issueTemporaryPassword(@Param("userNo") Long userNo, @Param("hash") String hash,
            @Param("modUserNo") Long modUserNo, @Param("now") LocalDateTime now);
}
