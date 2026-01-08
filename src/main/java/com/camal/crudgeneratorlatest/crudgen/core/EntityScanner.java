package com.camal.crudgeneratorlatest.crudgen.core;

import jakarta.persistence.Entity;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import java.util.ArrayList;
import java.util.List;

public class EntityScanner {

    public List<Class<?>> findEntities(String basePackage) {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);

        scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));

        List<Class<?>> result = new ArrayList<>();
        scanner.findCandidateComponents(basePackage).forEach(bd -> {
            String className = bd.getBeanClassName();
            try {
                result.add(Class.forName(className));
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException("Entity class not found: " + className, e);
            }
        });

        return result;
    }
}
