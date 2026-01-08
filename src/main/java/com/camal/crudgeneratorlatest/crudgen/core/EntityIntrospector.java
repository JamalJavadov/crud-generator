package com.camal.crudgeneratorlatest.crudgen.core;

import com.camal.crudgeneratorlatest.crudgen.core.model.*;
import com.camal.crudgeneratorlatest.crudgen.core.util.TypeUtils;
import jakarta.persistence.*;

import java.lang.reflect.*;
import java.util.*;
import java.util.stream.Collectors;

public class EntityIntrospector {

    public EntityInfo toEntityInfo(Class<?> entityClass) {
        Field idField = findIdField(entityClass);
        if (idField == null) {
            throw new IllegalStateException("No @Id/@EmbeddedId field found in entity: " + entityClass.getName());
        }

        List<Field> fields = Arrays.stream(entityClass.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .filter(f -> !Modifier.isTransient(f.getModifiers()))
                .filter(f -> !f.isAnnotationPresent(Transient.class))
                .toList();

        List<RelationInfo> relations = fields.stream()
                .map(this::toRelationInfoOrNull)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        Set<String> relationNames = relations.stream()
                .map(RelationInfo::fieldName)
                .collect(Collectors.toSet());

        List<ScalarFieldInfo> scalars = fields.stream()
                .filter(f -> !f.getName().equals(idField.getName()))
                .filter(f -> !relationNames.contains(f.getName()))
                .filter(f -> TypeUtils.isSimpleScalar(f.getType())) // only simple scalars for DTO/search/spec clean
                .map(f -> new ScalarFieldInfo(f.getName(), f.getType()))
                .toList();

        return new EntityInfo(
                entityClass,
                entityClass.getSimpleName(),
                entityClass.getPackageName(),
                idField.getName(),
                idField.getType(),
                scalars,
                relations
        );
    }

    private Field findIdField(Class<?> cls) {
        for (Field f : cls.getDeclaredFields()) {
            if (f.isAnnotationPresent(Id.class) || f.isAnnotationPresent(EmbeddedId.class)) return f;
        }
        Class<?> parent = cls.getSuperclass();
        if (parent != null && parent != Object.class) return findIdField(parent);
        return null;
    }

    private RelationInfo toRelationInfoOrNull(Field f) {
        if (f.isAnnotationPresent(ManyToOne.class)) {
            ManyToOne a = f.getAnnotation(ManyToOne.class);
            // owning always (ManyToOne doesn't have mappedBy)
            return new RelationInfo(f.getName(), RelationKind.MANY_TO_ONE, f.getType(), false, null, true);
        }
        if (f.isAnnotationPresent(OneToOne.class)) {
            OneToOne a = f.getAnnotation(OneToOne.class);
            boolean owning = a.mappedBy() == null || a.mappedBy().isBlank();
            return new RelationInfo(f.getName(), RelationKind.ONE_TO_ONE, f.getType(), false, null, owning);
        }
        if (f.isAnnotationPresent(OneToMany.class)) {
            OneToMany a = f.getAnnotation(OneToMany.class);
            boolean owning = a.mappedBy() == null || a.mappedBy().isBlank(); // unidirectional possible
            Class<?> target = extractGeneric(f);
            return new RelationInfo(f.getName(), RelationKind.ONE_TO_MANY, target, true, f.getType(), owning);
        }
        if (f.isAnnotationPresent(ManyToMany.class)) {
            ManyToMany a = f.getAnnotation(ManyToMany.class);
            boolean owning = a.mappedBy() == null || a.mappedBy().isBlank();
            Class<?> target = extractGeneric(f);
            return new RelationInfo(f.getName(), RelationKind.MANY_TO_MANY, target, true, f.getType(), owning);
        }
        return null;
    }

    private Class<?> extractGeneric(Field f) {
        Type t = f.getGenericType();
        if (t instanceof ParameterizedType pt) {
            Type arg = pt.getActualTypeArguments()[0];
            if (arg instanceof Class<?> c) return c;
        }
        throw new IllegalStateException("Cannot resolve generic type for: " + f.getDeclaringClass().getName() + "." + f.getName());
    }
}
