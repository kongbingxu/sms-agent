package com.br.sms.agenttask;

import com.br.cloud.boot.EnablePrometheusEndpoint;
import com.br.cloud.datasource.EnableDataSourcePrometheus;
import com.br.cloud.jvm.EnablePrometheusJvm;
import com.br.cloud.web.EnablePrometheusTiming;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.actuate.autoconfigure.metrics.export.prometheus.PrometheusMetricsExportAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.metrics.jdbc.DataSourcePoolMetricsAutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * SMS Agent Task Service Application
 *
 * @author Generated
 */
@SpringBootApplication(scanBasePackages = {"com.br.sms.agenttask", "com.br.sms.agentcommon","com.br.encrypt"},
        exclude = {
                PrometheusMetricsExportAutoConfiguration.class,
                DataSourcePoolMetricsAutoConfiguration.class
        })
@MapperScan({"com.br.sms.agentcommon.mapper"})
@EnablePrometheusEndpoint
@EnablePrometheusJvm
@EnablePrometheusTiming
@EnableDataSourcePrometheus
public class SmsAgentTaskApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmsAgentTaskApplication.class, args);
    }
}
