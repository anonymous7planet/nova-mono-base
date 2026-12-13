package com.nova.base.global.common.code;

import com.nova.base.global.exception.CommonErrorCode;
import com.nova.base.global.exception.NotFoundException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

/**
 * 애플리케이션 패키지에서 CommonCode 를 구현한 enum 을 모두 찾아 보관한다.
 * 새 공통코드 enum 을 만들면 등록 작업 없이 자동으로 조회 API 에 나타난다.
 */
@Slf4j
@Component
public class CommonCodeRegistry {

    private final Map<String, List<CodeResponse>> codes;

    public CommonCodeRegistry(BeanFactory beanFactory) {
        this.codes = Collections.unmodifiableMap(scan(AutoConfigurationPackages.get(beanFactory)));
        log.info("공통코드 {}개 등록: {}", codes.size(), codes.keySet());
    }

    /** 전체 공통코드 (key: enum 클래스 이름) */
    public Map<String, List<CodeResponse>> findAll() {
        return codes;
    }

    /** 특정 공통코드 그룹 조회. 없으면 NotFoundException */
    public List<CodeResponse> findByName(String name) {
        List<CodeResponse> found = codes.get(name);
        if (found == null) {
            throw new NotFoundException(CommonErrorCode.RESOURCE_NOT_FOUND, "존재하지 않는 공통코드입니다: " + name);
        }
        return found;
    }

    private static Map<String, List<CodeResponse>> scan(List<String> basePackages) {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition beanDefinition) {
                return beanDefinition.getMetadata().isIndependent();
            }
        };
        scanner.addIncludeFilter(new AssignableTypeFilter(CommonCode.class));

        Map<String, List<CodeResponse>> result = new TreeMap<>();
        ClassLoader classLoader = ClassUtils.getDefaultClassLoader();
        for (String basePackage : basePackages) {
            scanner.findCandidateComponents(basePackage).forEach(bd -> {
                Class<?> type = ClassUtils.resolveClassName(bd.getBeanClassName(), classLoader);
                if (type.isEnum() && CommonCode.class.isAssignableFrom(type)) {
                    List<CodeResponse> values = Arrays.stream(type.getEnumConstants())
                            .map(e -> new CodeResponse(
                                    ((Enum<?>) e).name(),
                                    ((CommonCode) e).getCode(),
                                    ((CommonCode) e).getDescription()))
                            .toList();
                    result.put(type.getSimpleName(), values);
                }
            });
        }
        return result;
    }
}
