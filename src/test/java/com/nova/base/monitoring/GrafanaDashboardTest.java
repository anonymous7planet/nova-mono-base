package com.nova.base.monitoring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Grafana 대시보드가 쓰는 지표가 실제로 앱에서 나오는지 확인 (이름이 틀리면 그래프가 비어 보임) */
@SpringBootTest
@AutoConfigureMetrics // 테스트에서는 지표 내보내기가 기본으로 꺼져 있어 /actuator/prometheus 를 켬
@AutoConfigureMockMvc
class GrafanaDashboardTest {

    private static final Path DASHBOARD = Path.of("monitoring/grafana/dashboards/nova-overview.json");
    private static final Pattern METRIC = Pattern.compile("\\b([a-z][a-z0-9_]*)\\{");

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JsonMapper jsonMapper;

    @Test
    @DisplayName("대시보드의 모든 지표 이름이 /actuator/prometheus 에 있다")
    void dashboardMetricsExist() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk()); // HTTP 지표 생성
        String scrape = mockMvc.perform(get("/actuator/prometheus"))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        Set<String> metrics = new TreeSet<>();
        JsonNode dashboard = jsonMapper.readTree(Files.readString(DASHBOARD));
        for (JsonNode panel : dashboard.path("panels")) {
            for (JsonNode target : panel.path("targets")) {
                Matcher m = METRIC.matcher(target.path("expr").asText());
                while (m.find()) {
                    metrics.add(m.group(1));
                }
            }
        }
        metrics.add("jvm_info"); // 서비스 선택 변수

        assertThat(metrics).hasSizeGreaterThan(10);
        assertThat(metrics).allSatisfy(metric -> assertThat(scrape).contains(metric));
    }
}
