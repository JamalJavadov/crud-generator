package com.camal.crudgeneratorlatest.crudgen.core.gen;

import com.camal.crudgeneratorlatest.crudgen.config.CrudGenProperties;
import com.camal.crudgeneratorlatest.crudgen.core.model.EntityInfo;
import com.camal.crudgeneratorlatest.crudgen.core.util.JavaFileWriter;
import com.camal.crudgeneratorlatest.crudgen.core.util.Naming;
import com.squareup.javapoet.*;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class ControllerGenerator {

    private final CrudGenProperties props;
    private final Path outRoot;

    public ControllerGenerator(CrudGenProperties props, Path outRoot) {
        this.props = props;
        this.outRoot = outRoot;
    }

    public void generate(List<EntityInfo> entities) throws IOException {
        String pkg = props.getBasePackage() + ".controller";
        String servicePkg = props.getBasePackage() + ".service";
        String dtoPkg = props.getBasePackage() + ".dto";
        String supportPkg = props.getBasePackage() + ".support";
        String groupsPkg = props.getBasePackage() + ".validation";

        ClassName apiResponse = ClassName.get(supportPkg, "ApiResponse");
        ClassName pageResponse = ClassName.get(supportPkg, "PageResponse");

        ClassName valid = ClassName.get("jakarta.validation", "Valid");
        ClassName validated = ClassName.get("org.springframework.validation.annotation", "Validated");

        ClassName tag = ClassName.get("io.swagger.v3.oas.annotations.tags", "Tag");
        ClassName operation = ClassName.get("io.swagger.v3.oas.annotations", "Operation");
        ClassName parameterObject = ClassName.get("org.springdoc.core.annotations", "ParameterObject");

        ClassName preAuthorize = ClassName.get("org.springframework.security.access.prepost", "PreAuthorize");
        ClassName requiredArgs = ClassName.get("lombok", "RequiredArgsConstructor");

        ClassName updateGroup = ClassName.get(groupsPkg, "ValidationGroups", "Update");

        ClassName restController = ClassName.get("org.springframework.web.bind.annotation", "RestController");
        ClassName requestMapping = ClassName.get("org.springframework.web.bind.annotation", "RequestMapping");
        ClassName requestBody = ClassName.get("org.springframework.web.bind.annotation", "RequestBody");
        ClassName pathVar = ClassName.get("org.springframework.web.bind.annotation", "PathVariable");
        ClassName modelAttr = ClassName.get("org.springframework.web.bind.annotation", "ModelAttribute");
        ClassName reqParam = ClassName.get("org.springframework.web.bind.annotation", "RequestParam");
        ClassName getMapping = ClassName.get("org.springframework.web.bind.annotation", "GetMapping");
        ClassName postMapping = ClassName.get("org.springframework.web.bind.annotation", "PostMapping");
        ClassName putMapping = ClassName.get("org.springframework.web.bind.annotation", "PutMapping");
        ClassName patchMapping = ClassName.get("org.springframework.web.bind.annotation", "PatchMapping");
        ClassName deleteMapping = ClassName.get("org.springframework.web.bind.annotation", "DeleteMapping");

        for (EntityInfo e : entities) {
            TypeName idType = TypeName.get(e.idType()).box();

            ClassName serviceType = ClassName.get(servicePkg, e.entitySimpleName() + "Service");
            ClassName createDto = ClassName.get(dtoPkg, e.entitySimpleName() + "CreateRequest");
            ClassName updateDto = ClassName.get(dtoPkg, e.entitySimpleName() + "UpdateRequest");
            ClassName patchDto = ClassName.get(dtoPkg, e.entitySimpleName() + "PatchRequest");
            ClassName respDto = ClassName.get(dtoPkg, e.entitySimpleName() + "Response");
            ClassName criteriaDto = ClassName.get(dtoPkg, e.entitySimpleName() + "SearchCriteria");
            ClassName bulkUpdateItem = ClassName.get(dtoPkg, e.entitySimpleName() + "BulkUpdateItem");

            String serviceField = Naming.lowerFirst(e.entitySimpleName()) + "Service";
            String plural = Naming.pluralize(e.entitySimpleName());
            String entityUpper = e.entitySimpleName().toUpperCase();
            String path = "/api/v1/" + plural.toLowerCase();

            // return types
            TypeName okResp = ParameterizedTypeName.get(
                    ClassName.get(ResponseEntity.class),
                    ParameterizedTypeName.get(apiResponse, respDto)
            );

            TypeName okPage = ParameterizedTypeName.get(
                    ClassName.get(ResponseEntity.class),
                    ParameterizedTypeName.get(apiResponse,
                            ParameterizedTypeName.get(pageResponse, respDto))
            );

            TypeName okVoid = ParameterizedTypeName.get(
                    ClassName.get(ResponseEntity.class),
                    ParameterizedTypeName.get(apiResponse, ClassName.get(Void.class))
            );

            FieldSpec serviceFieldSpec = FieldSpec.builder(serviceType, serviceField, Modifier.PRIVATE, Modifier.FINAL).build();

            // create
            MethodSpec create = MethodSpec.methodBuilder("create")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(postMapping)
                    .addAnnotation(AnnotationSpec.builder(operation).addMember("summary", "$S", "Create " + e.entitySimpleName()).build())
                    .addAnnotation(AnnotationSpec.builder(preAuthorize).addMember("value", "$S", "hasAuthority('" + entityUpper + "_CREATE')").build())
                    .returns(okResp)
                    .addParameter(ParameterSpec.builder(createDto, "body")
                            .addAnnotation(valid)
                            .addAnnotation(requestBody)
                            .build())
                    .addStatement("return $T.status($T.CREATED).body($T.ok($N.create(body)))",
                            ResponseEntity.class, HttpStatus.class, apiResponse, serviceField)
                    .build();

            // getById
            MethodSpec getById = MethodSpec.methodBuilder("getById")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(AnnotationSpec.builder(getMapping).addMember("value", "$S", "/{id}").build())
                    .addAnnotation(AnnotationSpec.builder(operation).addMember("summary", "$S", "Get " + e.entitySimpleName() + " by id").build())
                    .addAnnotation(AnnotationSpec.builder(preAuthorize).addMember("value", "$S", "hasAuthority('" + entityUpper + "_READ')").build())
                    .returns(okResp)
                    .addParameter(ParameterSpec.builder(idType, "id").addAnnotation(pathVar).build())
                    .addStatement("return $T.ok($T.ok($N.getById(id)))", ResponseEntity.class, apiResponse, serviceField)
                    .build();

            // search
            MethodSpec search = MethodSpec.methodBuilder("search")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(getMapping)
                    .addAnnotation(AnnotationSpec.builder(operation).addMember("summary", "$S", "Search " + plural).build())
                    .addAnnotation(AnnotationSpec.builder(preAuthorize).addMember("value", "$S", "hasAuthority('" + entityUpper + "_READ')").build())
                    .returns(okPage)
                    .addParameter(ParameterSpec.builder(criteriaDto, "criteria").addAnnotation(modelAttr).build())
                    .addParameter(ParameterSpec.builder(Pageable.class, "pageable").addAnnotation(parameterObject).build())
                    .addStatement("return $T.ok($T.ok($N.search(criteria, pageable)))", ResponseEntity.class, apiResponse, serviceField)
                    .build();

            // replace PUT
            MethodSpec replace = MethodSpec.methodBuilder("replace")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(AnnotationSpec.builder(putMapping).addMember("value", "$S", "/{id}").build())
                    .addAnnotation(AnnotationSpec.builder(operation).addMember("summary", "$S", "Replace " + e.entitySimpleName() + " (PUT)").build())
                    .addAnnotation(AnnotationSpec.builder(preAuthorize).addMember("value", "$S", "hasAuthority('" + entityUpper + "_UPDATE')").build())
                    .returns(okResp)
                    .addParameter(ParameterSpec.builder(idType, "id").addAnnotation(pathVar).build())
                    .addParameter(ParameterSpec.builder(updateDto, "body")
                            .addAnnotation(valid)
                            .addAnnotation(AnnotationSpec.builder(validated).addMember("value", "$T.class", updateGroup).build())
                            .addAnnotation(requestBody)
                            .build())
                    .addStatement("return $T.ok($T.ok($N.replace(id, body)))", ResponseEntity.class, apiResponse, serviceField)
                    .build();

            // patch PATCH
            MethodSpec patch = MethodSpec.methodBuilder("patch")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(AnnotationSpec.builder(patchMapping).addMember("value", "$S", "/{id}").build())
                    .addAnnotation(AnnotationSpec.builder(operation).addMember("summary", "$S", "Patch " + e.entitySimpleName() + " (PATCH)").build())
                    .addAnnotation(AnnotationSpec.builder(preAuthorize).addMember("value", "$S", "hasAuthority('" + entityUpper + "_UPDATE')").build())
                    .returns(okResp)
                    .addParameter(ParameterSpec.builder(idType, "id").addAnnotation(pathVar).build())
                    .addParameter(ParameterSpec.builder(patchDto, "body")
                            .addAnnotation(valid)
                            .addAnnotation(requestBody)
                            .build())
                    .addStatement("return $T.ok($T.ok($N.patch(id, body)))", ResponseEntity.class, apiResponse, serviceField)
                    .build();

            // delete
            MethodSpec delete = MethodSpec.methodBuilder("delete")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(AnnotationSpec.builder(deleteMapping).addMember("value", "$S", "/{id}").build())
                    .addAnnotation(AnnotationSpec.builder(operation).addMember("summary", "$S", "Delete " + e.entitySimpleName()).build())
                    .addAnnotation(AnnotationSpec.builder(preAuthorize).addMember("value", "$S", "hasAuthority('" + entityUpper + "_DELETE')").build())
                    .returns(okVoid)
                    .addParameter(ParameterSpec.builder(idType, "id").addAnnotation(pathVar).build())
                    .addStatement("$N.delete(id)", serviceField)
                    .addStatement("return $T.ok($T.ok(null))", ResponseEntity.class, apiResponse)
                    .build();

            // bulk create
            TypeName listCreate = ParameterizedTypeName.get(ClassName.get(List.class), createDto);
            TypeName listResp = ParameterizedTypeName.get(ClassName.get(List.class), respDto);
            TypeName okListResp = ParameterizedTypeName.get(ClassName.get(ResponseEntity.class), ParameterizedTypeName.get(apiResponse, listResp));

            MethodSpec bulkCreate = MethodSpec.methodBuilder("bulkCreate")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(AnnotationSpec.builder(postMapping).addMember("value", "$S", "/bulk").build())
                    .addAnnotation(AnnotationSpec.builder(operation).addMember("summary", "$S", "Bulk create " + plural).build())
                    .addAnnotation(AnnotationSpec.builder(preAuthorize).addMember("value", "$S", "hasAuthority('" + entityUpper + "_BULK')").build())
                    .returns(okListResp)
                    .addParameter(ParameterSpec.builder(listCreate, "items").addAnnotation(valid).addAnnotation(requestBody).build())
                    .addStatement("return $T.status($T.CREATED).body($T.ok($N.createBulk(items)))",
                            ResponseEntity.class, HttpStatus.class, apiResponse, serviceField)
                    .build();

            // bulk replace
            TypeName listBulk = ParameterizedTypeName.get(ClassName.get(List.class), bulkUpdateItem);
            MethodSpec bulkReplace = MethodSpec.methodBuilder("bulkReplace")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(AnnotationSpec.builder(putMapping).addMember("value", "$S", "/bulk").build())
                    .addAnnotation(AnnotationSpec.builder(operation).addMember("summary", "$S", "Bulk replace " + plural).build())
                    .addAnnotation(AnnotationSpec.builder(preAuthorize).addMember("value", "$S", "hasAuthority('" + entityUpper + "_BULK')").build())
                    .returns(okListResp)
                    .addParameter(ParameterSpec.builder(listBulk, "items").addAnnotation(valid).addAnnotation(requestBody).build())
                    .addStatement("return $T.ok($T.ok($N.replaceBulk(items)))", ResponseEntity.class, apiResponse, serviceField)
                    .build();

            // bulk delete by ids
            TypeName listIds = ParameterizedTypeName.get(ClassName.get(List.class), idType);
            MethodSpec bulkDelete = MethodSpec.methodBuilder("bulkDelete")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(AnnotationSpec.builder(deleteMapping).addMember("value", "$S", "/bulk").build())
                    .addAnnotation(AnnotationSpec.builder(operation).addMember("summary", "$S", "Bulk delete " + plural).build())
                    .addAnnotation(AnnotationSpec.builder(preAuthorize).addMember("value", "$S", "hasAuthority('" + entityUpper + "_BULK')").build())
                    .returns(okVoid)
                    .addParameter(ParameterSpec.builder(listIds, "ids").addAnnotation(AnnotationSpec.builder(reqParam).addMember("value", "$S", "ids").build()).build())
                    .addStatement("$N.deleteByIds(ids)", serviceField)
                    .addStatement("return $T.ok($T.ok(null))", ResponseEntity.class, apiResponse)
                    .build();

            TypeSpec controller = TypeSpec.classBuilder(e.entitySimpleName() + "Controller")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(requiredArgs)
                    .addAnnotation(restController)
                    .addAnnotation(AnnotationSpec.builder(requestMapping).addMember("value", "$S", path).build())
                    .addAnnotation(AnnotationSpec.builder(tag).addMember("name", "$S", plural).build())
                    .addAnnotation(AnnotationSpec.builder(Generated.class).addMember("value", "$S", "crudgen").build())
                    .addField(serviceFieldSpec)
                    .addMethod(create)
                    .addMethod(getById)
                    .addMethod(search)
                    .addMethod(replace)
                    .addMethod(patch)
                    .addMethod(delete)
                    .addMethod(bulkCreate)
                    .addMethod(bulkReplace)
                    .addMethod(bulkDelete)
                    .build();

            JavaFileWriter.write(JavaFile.builder(pkg, controller).build(), outRoot, props.isOverwrite());
        }
    }
}
