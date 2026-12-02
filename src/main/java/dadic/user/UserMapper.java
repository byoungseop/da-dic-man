package dadic.user;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
            @Param("procDttm") LocalDateTime procDttm);
}
