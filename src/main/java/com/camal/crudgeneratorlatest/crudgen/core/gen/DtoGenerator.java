package com.camal.crudgeneratorlatest.crudgen.core.gen;

import com.camal.crudgeneratorlatest.crudgen.config.CrudGenProperties;
import com.camal.crudgeneratorlatest.crudgen.core.model.EntityInfo;
import com.camal.crudgeneratorlatest.crudgen.core.model.RelationInfo;
import com.camal.crudgeneratorlatest.crudgen.core.model.ScalarFieldInfo;
import com.camal.crudgeneratorlatest.crudgen.core.util.JavaFileWriter;
import com.squareup.javapoet.*;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.*;

public class DtoGenerator {

    private final CrudGenProperties props;
    private final Path outRoot;

    public DtoGenerator(CrudGenProperties props, Path outRoot) {
        this.props = props;
        this.outRoot = outRoot;
    }

    public void generate(List<EntityInfo> entities, Map<Class<?>, EntityInfo> byClass) throws IOException {
        String pkg = props.getBasePackage() + ".dto";
        String groupsPkg = props.getBasePackage() + ".validation";

        for (EntityInfo e : entities) {
            JavaFileWriter.write(JavaFile.builder(pkg,
                    buildLombokDto(
                            e.entitySimpleName() + "CreateRequest",
                            createFields(e, byClass),
                            true
                    )
            ).build(), outRoot, props.isOverwrite());

            JavaFileWriter.write(JavaFile.builder(pkg,
                    buildLombokDto(
                            e.entitySimpleName() + "UpdateRequest",
                            updateFields(e, byClass, groupsPkg),
                            true
                    )
            ).build(), outRoot, props.isOverwrite());

            JavaFileWriter.write(JavaFile.builder(pkg,
                    buildLombokDto(
                            e.entitySimpleName() + "PatchRequest",
                            patchFields(e, byClass),
                            true
                    )
            ).build(), outRoot, props.isOverwrite());

            JavaFileWriter.write(JavaFile.builder(pkg,
                    buildLombokDto(
                            e.entitySimpleName() + "Response",
                            responseFields(e, byClass),
                            true
                    )
            ).build(), outRoot, props.isOverwrite());

            JavaFileWriter.write(JavaFile.builder(pkg,
                    buildLombokDto(
                            e.entitySimpleName() + "SearchCriteria",
                            searchCriteriaFields(e, byClass),
                            false
                    )
            ).build(), outRoot, props.isOverwrite());

            JavaFileWriter.write(JavaFile.builder(pkg,
                    buildLombokDto(
                            e.entitySimpleName() + "BulkUpdateItem",
                            bulkUpdateItemFields(e),
                            false
                    )
            ).build(), outRoot, props.isOverwrite());
        }
    }

    private List<FieldSpec> createFields(EntityInfo e, Map<Class<?>, EntityInfo> byClass) {
        List<FieldSpec> fields = new ArrayList<>();

        for (ScalarFieldInfo sf : e.scalarFields()) {
            Field entityField = findField(e.entityClass(), sf.fieldName());
            TypeName t = TypeName.get(sf.fieldType()).box();

            FieldSpec.Builder fb = FieldSpec.builder(t, sf.fieldName(), Modifier.PRIVATE);

            for (AnnotationSpec a : resolveValidationAnnotations(entityField, true)) {
                fb.addAnnotation(a);
            }

            if (shouldInferNotNull(entityField)) {
                fb.addAnnotation(notNullAnn());
            }

            fields.add(fb.build());
        }

        for (RelationInfo r : e.relations()) {
            if (!r.owning()) continue;
            EntityInfo target = byClass.get(r.targetEntity());
            if (target == null) continue;

            TypeName idType = TypeName.get(target.idType()).box();

            if (!r.collection()) {
                Field relField = findField(e.entityClass(), r.fieldName());
                FieldSpec.Builder fb = FieldSpec.builder(idType, r.fieldName() + "Id", Modifier.PRIVATE);
                if (shouldInferRelationNotNull(relField)) {
                    fb.addAnnotation(notNullAnn());
                }
                fields.add(fb.build());
            } else {
                TypeName listType = ParameterizedTypeName.get(ClassName.get(List.class), idType);
                fields.add(FieldSpec.builder(listType, r.fieldName() + "Ids", Modifier.PRIVATE).build());
            }
        }

        return fields;
    }

    private List<FieldSpec> updateFields(EntityInfo e, Map<Class<?>, EntityInfo> byClass, String groupsPkg) {
        List<FieldSpec> fields = new ArrayList<>();
        ClassName updateGroup = ClassName.get(groupsPkg, "ValidationGroups", "Update");

        for (ScalarFieldInfo sf : e.scalarFields()) {
            Field entityField = findField(e.entityClass(), sf.fieldName());
            TypeName t = TypeName.get(sf.fieldType()).box();

            FieldSpec.Builder fb = FieldSpec.builder(t, sf.fieldName(), Modifier.PRIVATE);

            for (AnnotationSpec a : resolveValidationAnnotations(entityField, false)) {
                fb.addAnnotation(a);
            }

            if (shouldInferNotNull(entityField)) {
                fb.addAnnotation(notNullAnnWithGroup(updateGroup));
            }

            fields.add(fb.build());
        }

        for (RelationInfo r : e.relations()) {
            if (!r.owning()) continue;
            EntityInfo target = byClass.get(r.targetEntity());
            if (target == null) continue;

            TypeName idType = TypeName.get(target.idType()).box();

            if (!r.collection()) {
                Field relField = findField(e.entityClass(), r.fieldName());
                FieldSpec.Builder fb = FieldSpec.builder(idType, r.fieldName() + "Id", Modifier.PRIVATE);

                if (shouldInferRelationNotNull(relField)) {
                    fb.addAnnotation(notNullAnnWithGroup(updateGroup));
                }
                fields.add(fb.build());
            } else {
                TypeName listType = ParameterizedTypeName.get(ClassName.get(List.class), idType);
                fields.add(FieldSpec.builder(listType, r.fieldName() + "Ids", Modifier.PRIVATE).build());
            }
        }

        return fields;
    }

    private List<FieldSpec> patchFields(EntityInfo e, Map<Class<?>, EntityInfo> byClass) {
        List<FieldSpec> fields = new ArrayList<>();

        for (ScalarFieldInfo sf : e.scalarFields()) {
            Field entityField = findField(e.entityClass(), sf.fieldName());
            TypeName t = TypeName.get(sf.fieldType()).box();

            FieldSpec.Builder fb = FieldSpec.builder(t, sf.fieldName(), Modifier.PRIVATE);

            for (AnnotationSpec a : resolveValidationAnnotations(entityField, false)) {
                fb.addAnnotation(a);
            }

            fields.add(fb.build());
        }

        for (RelationInfo r : e.relations()) {
            if (!r.owning()) continue;
            EntityInfo target = byClass.get(r.targetEntity());
            if (target == null) continue;

            TypeName idType = TypeName.get(target.idType()).box();

            if (!r.collection()) {
                fields.add(FieldSpec.builder(idType, r.fieldName() + "Id", Modifier.PRIVATE).build());
            } else {
                TypeName listType = ParameterizedTypeName.get(ClassName.get(List.class), idType);
                fields.add(FieldSpec.builder(listType, r.fieldName() + "Ids", Modifier.PRIVATE).build());
            }
        }

        return fields;
    }

    private List<FieldSpec> responseFields(EntityInfo e, Map<Class<?>, EntityInfo> byClass) {
        List<FieldSpec> fields = new ArrayList<>();

        fields.add(FieldSpec.builder(TypeName.get(e.idType()).box(), "id", Modifier.PRIVATE).build());

        for (ScalarFieldInfo sf : e.scalarFields()) {
            fields.add(FieldSpec.builder(TypeName.get(sf.fieldType()).box(), sf.fieldName(), Modifier.PRIVATE).build());
        }

        for (RelationInfo r : e.relations()) {
            if (!r.owning()) continue;
            EntityInfo target = byClass.get(r.targetEntity());
            if (target == null) continue;

            TypeName idType = TypeName.get(target.idType()).box();

            if (!r.collection()) {
                fields.add(FieldSpec.builder(idType, r.fieldName() + "Id", Modifier.PRIVATE).build());
            } else {
                TypeName listType = ParameterizedTypeName.get(ClassName.get(List.class), idType);
                fields.add(FieldSpec.builder(listType, r.fieldName() + "Ids", Modifier.PRIVATE).build());
            }
        }

        return fields;
    }

    private List<FieldSpec> searchCriteriaFields(EntityInfo e, Map<Class<?>, EntityInfo> byClass) {
        List<FieldSpec> fields = new ArrayList<>();

        fields.add(FieldSpec.builder(TypeName.get(e.idType()).box(), "id", Modifier.PRIVATE).build());

        for (ScalarFieldInfo sf : e.scalarFields()) {
            fields.add(FieldSpec.builder(TypeName.get(sf.fieldType()).box(), sf.fieldName(), Modifier.PRIVATE).build());
        }

        for (RelationInfo r : e.relations()) {
            if (!r.owning()) continue;
            EntityInfo target = byClass.get(r.targetEntity());
            if (target == null) continue;

            TypeName idType = TypeName.get(target.idType()).box();
            if (!r.collection()) {
                fields.add(FieldSpec.builder(idType, r.fieldName() + "Id", Modifier.PRIVATE).build());
            } else {
                TypeName listType = ParameterizedTypeName.get(ClassName.get(List.class), idType);
                fields.add(FieldSpec.builder(listType, r.fieldName() + "Ids", Modifier.PRIVATE).build());
            }
        }

        return fields;
    }

    private List<FieldSpec> bulkUpdateItemFields(EntityInfo e) {
        List<FieldSpec> fields = new ArrayList<>();

        fields.add(FieldSpec.builder(TypeName.get(e.idType()).box(), "id", Modifier.PRIVATE)
                .addAnnotation(notNullAnn())
                .build());

        ClassName updateDto = ClassName.get(props.getBasePackage() + ".dto", e.entitySimpleName() + "UpdateRequest");
        fields.add(FieldSpec.builder(updateDto, "update", Modifier.PRIVATE)
                .addAnnotation(notNullAnn())
                .build());

        return fields;
    }

    private TypeSpec buildLombokDto(String name, List<FieldSpec> fields, boolean builder) {
        ClassName getter = ClassName.get("lombok", "Getter");
        ClassName setter = ClassName.get("lombok", "Setter");
        ClassName noArgs = ClassName.get("lombok", "NoArgsConstructor");
        ClassName allArgs = ClassName.get("lombok", "AllArgsConstructor");
        ClassName bldr = ClassName.get("lombok", "Builder");

        TypeSpec.Builder b = TypeSpec.classBuilder(name)
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(getter)
                .addAnnotation(setter)
                .addAnnotation(noArgs)
                .addAnnotation(allArgs)
                .addAnnotation(AnnotationSpec.builder(Generated.class).addMember("value", "$S", "crudgen").build());

        if (builder) {
            b.addAnnotation(bldr);
        }

        for (FieldSpec f : fields) b.addField(f);
        return b.build();
    }

    private List<AnnotationSpec> resolveValidationAnnotations(Field entityField, boolean includeRequired) {
        List<AnnotationSpec> specs = new ArrayList<>();
        for (Annotation ann : entityField.getAnnotations()) {
            String n = ann.annotationType().getName();
            boolean isValidation = n.startsWith("jakarta.validation.") || n.startsWith("org.hibernate.validator.");
            if (!isValidation) continue;

            if (!includeRequired && (n.endsWith(".NotNull") || n.endsWith(".NotBlank") || n.endsWith(".NotEmpty"))) {
                continue;
            }

            specs.add(AnnotationSpec.get(ann));
        }
        return specs;
    }

    private boolean shouldInferNotNull(Field f) {
        if (f.getType().isPrimitive()) return true;
        Column c = f.getAnnotation(Column.class);
        if (c != null && !c.nullable()) return true;
        return false;
    }

    private boolean shouldInferRelationNotNull(Field relField) {
        ManyToOne m2o = relField.getAnnotation(ManyToOne.class);
        if (m2o != null && !m2o.optional()) return true;

        OneToOne o2o = relField.getAnnotation(OneToOne.class);
        if (o2o != null && !o2o.optional()) return true;

        JoinColumn jc = relField.getAnnotation(JoinColumn.class);
        if (jc != null && !jc.nullable()) return true;

        return false;
    }

    private AnnotationSpec notNullAnn() {
        return AnnotationSpec.builder(ClassName.get("jakarta.validation.constraints", "NotNull")).build();
    }

    private AnnotationSpec notNullAnnWithGroup(ClassName group) {
        return AnnotationSpec.builder(ClassName.get("jakarta.validation.constraints", "NotNull"))
                .addMember("groups", "$T.class", group)
                .build();
    }

    private Field findField(Class<?> cls, String name) {
        Class<?> c = cls;
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {}
            c = c.getSuperclass();
        }
        throw new IllegalStateException("Field not found: " + cls.getName() + "." + name);
    }
}
