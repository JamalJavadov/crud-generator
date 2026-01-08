package com.camal.crudgeneratorlatest.crudgen.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(CrudGenProperties.class)
public class CrudGenConfig {
}
