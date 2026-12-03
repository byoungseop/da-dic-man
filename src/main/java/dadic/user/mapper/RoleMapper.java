package dadic.user.mapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface RoleMapper {

    int countRoles();

    /** 롤 테이블의 ADMIN 행을 잠근다(LR-04). 트랜잭션 안에서만 쓴다 */
    String lockAdminRole();
}
