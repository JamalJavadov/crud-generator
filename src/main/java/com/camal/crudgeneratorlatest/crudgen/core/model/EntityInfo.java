package com.camal.crudgeneratorlatest.crudgen.core.model;

import java.util.List;

public record EntityInfo(
        Class<?> entityClass,
        String entitySimpleName,
        String entityPackage,
        String idFieldName,
        Class<?> idType,
        List<ScalarFieldInfo> scalarFields,
        List<RelationInfo> relations
) {}
