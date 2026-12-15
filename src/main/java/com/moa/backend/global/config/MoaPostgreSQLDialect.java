package com.moa.backend.global.config;

import org.hibernate.dialect.PostgreSQLDialect;

public class MoaPostgreSQLDialect extends PostgreSQLDialect {

    @Override
    public String getCheckCondition(String columnName, Class<? extends Enum<?>> enumType) {
        // 코드값 추가 시 DB 변경이 필요 없도록 문자열 enum의 허용값 목록은 생성하지 않는다.
        return null;
    }
}
