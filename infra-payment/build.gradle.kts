// 나가는 어댑터 · 토스페이먼츠 (application의 결제 포트를 구현)
plugins {
    id("ticketon.java-conventions")
}

dependencies {
    implementation(project(":application"))
    implementation(project(":domain"))
    implementation(project(":common"))
    implementation("org.springframework:spring-context")
    // 토스 API 호출(RestClient)과 JSON 변환
    implementation("org.springframework:spring-web")
    implementation("tools.jackson.core:jackson-databind")

    // 실제 키 없이 토스 응답을 흉내 낸다 (MockRestServiceServer)
    testImplementation("org.springframework:spring-test")
    testImplementation("org.hamcrest:hamcrest")
    testRuntimeOnly("org.skyscreamer:jsonassert")
}
