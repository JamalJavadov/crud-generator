package com.camal.crudgeneratorlatest.crudgen.core.model;

public record RelationInfo(
        String fieldName,
        RelationKind kind,
        Class<?> targetEntity,
        boolean collection,
        Class<?> collectionRawType, // List/Set
        boolean owning
) {}
