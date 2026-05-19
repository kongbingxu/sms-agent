package com.br.sms.agentcommon.mysqlInterceptor;

import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import com.br.sms.agentcommon.config.MyBatisPlusConfig;
import org.apache.ibatis.session.SqlSessionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
import java.util.List;

@Configuration
@AutoConfigureAfter({MybatisPlusAutoConfiguration.class, MyBatisPlusConfig.class})
public class MyDataPermissionAutoConfiguration {
    @Autowired
    private List<SqlSessionFactory> sqlSessionFactoryList;

    @PostConstruct
    public void addMyInterceptor() {
        DataPermissionInterceptor e = new DataPermissionInterceptor();
        for (SqlSessionFactory sqlSessionFactory : sqlSessionFactoryList) {
            sqlSessionFactory.getConfiguration().addInterceptor(e);
        }
    }

}
