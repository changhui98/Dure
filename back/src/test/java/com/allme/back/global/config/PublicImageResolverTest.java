package com.allme.back.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.allme.back.global.config.WebConfig.PublicImageResolver;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.FileUrlResource;
import org.springframework.core.io.Resource;

class PublicImageResolverTest {

    @TempDir
    Path imagesRoot;

    private Resource location;
    private final PublicImageResolver resolver = new PublicImageResolver();

    @BeforeEach
    void setUp() throws IOException {
        Files.createDirectories(imagesRoot.resolve("profile"));
        Files.createDirectories(imagesRoot.resolve("application"));
        Files.write(imagesRoot.resolve("profile/profile_1.jpg"), new byte[] {1});
        Files.write(imagesRoot.resolve("application/application_1.jpg"), new byte[] {1});
        location = new FileUrlResource(imagesRoot.toUri().toURL());
    }

    @Test
    @DisplayName("공개 용도 디렉터리의 파일은 그대로 서빙된다")
    void publicDir_served() throws IOException {
        assertThat(resolver.getResource("profile/profile_1.jpg", location)).isNotNull();
    }

    @Test
    @DisplayName("보호 용도(application) 디렉터리는 정적 서빙에서 제외된다 — 대소문자를 바꿔도 마찬가지")
    void protectedDir_blocked() throws IOException {
        assertThat(resolver.getResource("application/application_1.jpg", location)).isNull();
        // 대소문자 무시 파일시스템(macOS 등)에서는 같은 파일로 해석된다 — 실제 경로 기준으로 막혀야 한다
        assertThat(resolver.getResource("APPLICATION/application_1.jpg", location)).isNull();
    }

}
