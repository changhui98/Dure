package com.allme.back.global.config;

import com.allme.back.file.domain.FilePurpose;
import com.allme.back.global.auth.RoleGuardInterceptor;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String[] allowedOrigins;
    private final String imagesRoot;
    private final RoleGuardInterceptor roleGuardInterceptor;

    public WebConfig(
        @Value("${cors.allowed-origins}") String[] allowedOrigins,
        @Value("${app.images-root}") String imagesRoot,
        RoleGuardInterceptor roleGuardInterceptor
    ) {
        this.allowedOrigins = allowedOrigins;
        this.imagesRoot = imagesRoot;
        this.roleGuardInterceptor = roleGuardInterceptor;
    }

    /** @RequireRole 역할 인가 가드 — 어노테이션 없는 API에는 아무 영향이 없다. */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(roleGuardInterceptor).addPathPatterns("/api/**");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins(allowedOrigins)
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            // 세션 쿠키(JSESSIONID)를 프론트(다른 오리진)와 주고받기 위함 —
            // 프론트 fetch도 credentials: "include"가 필요하다
            .allowCredentials(true);
    }

    /**
     * 업로드 이미지 정적 서빙 — /images/** → 저장소 루트 images/ 디렉터리.
     * 보호 용도(FilePurpose.protectedAccess — 사업자등록증 등) 디렉터리는 여기서 404로 막고,
     * 소유 도메인의 인가 엔드포인트만 내려준다.
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Path.of(imagesRoot).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/images/**")
            .addResourceLocations(location)
            // 캐시 없는 체인 — 업로드·삭제가 잦아 경로 해석을 캐시하지 않는다
            .resourceChain(false)
            .addResolver(new PublicImageResolver());
    }

    /**
     * 보호 디렉터리를 걸러내는 리졸버. 요청 경로 문자열이 아니라 해석된 파일의 실제 경로(toRealPath)로
     * 판단한다 — 대소문자를 구분하지 않는 파일시스템에서 /images/APPLICATION/… 같은 우회를 막기 위함.
     */
    static class PublicImageResolver extends PathResourceResolver {

        private static final Set<String> PROTECTED_DIRS = Arrays.stream(FilePurpose.values())
            .filter(FilePurpose::isProtectedAccess)
            .map(purpose -> purpose.getDir().toLowerCase(Locale.ROOT))
            .collect(Collectors.toUnmodifiableSet());

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource resource = super.getResource(resourcePath, location);
            if (resource == null || !resource.isFile() || !location.isFile()) {
                return resource;
            }
            Path root = location.getFile().toPath().toRealPath();
            Path real = resource.getFile().toPath().toRealPath();
            if (!real.startsWith(root)) {
                return null;
            }
            Path relative = root.relativize(real);
            String topDir = relative.getName(0).toString().toLowerCase(Locale.ROOT);
            return relative.getNameCount() > 1 && PROTECTED_DIRS.contains(topDir) ? null : resource;
        }

    }

}
