# da-dic-man

Simple DB Data Dictionary Management (DA-DIC-MAN)

설계 문서는 `docs`, 소스는 저장소 루트(`src`)에 있다. 진행 상황은 [docs/app-design/00-진행기록.md](docs/app-design/00-진행기록.md)를 본다.

## 개발 환경 실행

필요한 것: Java 21, PostgreSQL 18에 만든 `dadic` 데이터베이스(테이블과 초기 데이터는 `docs/data-design/ddl`).

1. `config/application-local.yml.example`을 `config/application-local.yml`로 복사해 DB 계정을 채운다. 이 파일은 저장소에 올리지 않는다. 비밀번호는 환경 변수 `SPRING_DATASOURCE_PASSWORD`로 줄 수도 있다.
2. 실행: `./gradlew bootRun` (http://localhost:8080)
3. 첫 ADMIN 만들기: 먼저 `./gradlew bootJar`로 jar를 만든 뒤, **저장소 루트에서** 대화형 터미널(PowerShell, 명령 프롬프트 등)에 `java -jar build/libs/dadic-0.1.0.jar admin 아이디(이메일)`을 실행한다. 비밀번호는 실행 중에 입력한다. `bootRun`으로는 실행할 수 없다(Gradle이 입출력을 가로채 대화형 터미널로 인식되지 않는다). 웹 서버가 켜져 있어도 된다(웹 포트를 쓰지 않는다).

## 테스트

- 단위 테스트: `./gradlew test`
- 통합 테스트(`FlowIT`)는 데이터를 만들기 때문에 **이름이 `dadic_it`인 일회용 DB에서만** 실행되며, 환경 변수 `DADIC_IT_URL`(끝이 `/dadic_it`), `DADIC_IT_USER`, `DADIC_IT_PASSWORD`가 있을 때만 돈다.
