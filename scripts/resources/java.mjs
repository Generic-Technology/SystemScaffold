// 每个资源拥有单独的类型、端点和 SQL。共用代码负责输入转换、范围、字段授权与审计。
import { renderMapper } from './java-mapper.mjs';

const types = { string: 'String', integer: 'Integer', boolean: 'Boolean', decimal: 'BigDecimal',
  date: 'LocalDate', reference: 'UUID' };

function identifier(name) {
  if (!/^[a-z][a-z0-9]*(?:_[a-z0-9]+)*$/.test(name)) throw new Error('资源或字段名称不合法');
  return name;
}

function renderResource(group, resource, files) {
  const id = identifier(resource.id);
  // 包和类型都加前缀，允许业务名与 Java 关键字、标准类型、运行时组件重名。
  const model = 'Biz' + id.replace(/(^|_)([a-z])/g, (_, before, c) => c.toUpperCase());
  const entity = model + 'Record';
  const pkg = `r_${id}`;
  const fields = resource.fields.map(f => ({
    ...f, member: 'v_' + identifier(f.name), java: types[f.type],
    references: f.references ? identifier(f.references) : null,
  }));
  function source(layer, type, body) {
    const module = layer.split('.')[0];
    const name = module === 'apiimpl' ? 'api-impl' : module;
    const prefix = `${group}.${layer}.${pkg}`;
    const file = `backend/sys-${name}/src/main/java/${prefix.replaceAll('.', '/')}/${type}.java`;
    if (Object.hasOwn(files, file)) throw new Error(`资源文件重名 ${file}`);
    files[file] = `package ${prefix};\n\n${body.trim()}\n`;
  }

  const base = `${group}.domain.model.resource`;
  const repository = `${group}.domain.repository.resource`;
  const services = `${group}.application.service.resource`;
  const operations = `${group}.application.resource`;
  const api = `${group}.api.resource`;
  const web = `${group}.apiimpl.web`;
  const abi = `${group}.apiimpl.resource`;
  const infra = `${group}.infra.repository.resource`;
  const app = model + 'ApplicationService';
  const hasType = kind => fields.some(f => f.type === kind);
  const imports = (hasType('decimal') ? 'import java.math.BigDecimal;\n' : '')
    + 'import java.time.Instant;\n' + (hasType('date') ? 'import java.time.LocalDate;\n' : '');

  source('domain.model.resource', entity, `
import ${group}.domain.model.DomainValueObject;
import ${base}.BusinessField;
import ${base}.BusinessRecord;

${imports}import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ${entity}(UUID id, UUID ownerId, UUID departmentId, Instant updatedAt, Content content)
        implements BusinessRecord {
    public static final List<BusinessField> FIELDS = List.of(
${fields.map(f => `            new BusinessField("${f.name}", ${JSON.stringify(f.label)}, BusinessField.Type.${f.type.toUpperCase()},
                    ${!!f.required}, ${!!f.sensitive}, ${f.type === 'string' ? f.length ?? 120 : 0}, ${JSON.stringify(f.references)})`).join(',\n')});

    public record Content(
${fields.map(f => `            ${f.java} ${f.member}`).join(',\n')}) implements DomainValueObject {}

    @Override
    public Map<String, Object> values() {
        var fields = new LinkedHashMap<String, Object>();
${fields.map(f => `        fields.put("${f.name}", content.${f.member}());`).join('\n')}
        return fields;
    }
}`);

  source('domain.repository.resource', model + 'Repository', `
import ${base}.${pkg}.${entity};
import ${repository}.BusinessRepository;

public interface ${model}Repository extends BusinessRepository<${entity}> {
}`);

  source('application.service.resource', app, `
import ${operations}.ResourceOperations.*;
import ${group}.application.service.ApplicationService;

public interface ${app} extends ApplicationService {
    Rows list(ListQuery query);
    Row get(GetQuery query);
    Row create(CreateCommand command);
    Row update(UpdateCommand command);
    Removed delete(DeleteCommand command);
}`);

  source('application.service.resource.impl', app + 'Impl', `
import ${operations}.ResourceService;
import ${services}.${pkg}.${app};
import ${base}.${pkg}.${entity};
import ${repository}.${pkg}.${model}Repository;

${imports}import java.util.Map;
import java.util.UUID;

public final class ${app}Impl extends ResourceService<${entity}> implements ${app} {
    public ${app}Impl(${model}Repository repository) {
        super("${id}", ${entity}.FIELDS, repository);
    }

    @Override
    protected ${entity} build(UUID id, UUID ownerId, UUID departmentId, Instant updatedAt, Map<String, Object> fields) {
        return new ${entity}(id, ownerId, departmentId, updatedAt, new ${entity}.Content(
${fields.map(f => `                (${f.java}) fields.get("${f.name}")`).join(',\n')}));
    }
}`);

  source('api.resource', model + 'Api', `
import ${group}.api.Api;
import ${api}.ResourceMessages.*;

public interface ${model}Api extends Api {
    ListResponse list(ListRequest request);
    RowResponse get(GetRequest request);
    RowResponse create(CreateRequest request);
    RowResponse update(UpdateRequest request);
    DeleteResponse delete(DeleteRequest request);
}`);

  source('apiimpl.resource', model + 'ApiImpl', `
import ${api}.ResourceMessages.*;
import ${api}.${pkg}.${model}Api;
import ${operations}.ResourceOperations.*;
import ${services}.${pkg}.${app};

public final class ${model}ApiImpl implements ${model}Api {
    private final ${app} service;

    public ${model}ApiImpl(${app} service) {
        this.service = service;
    }

    @Override
    public ListResponse list(ListRequest request) {
        return new ListResponse(service.list(new ListQuery()).items().stream().map(${model}ApiImpl::response).toList());
    }

    @Override
    public RowResponse get(GetRequest request) {
        return response(service.get(new GetQuery(request.id())));
    }

    @Override
    public RowResponse create(CreateRequest request) {
        return response(service.create(new CreateCommand(request.fields())));
    }

    @Override
    public RowResponse update(UpdateRequest request) {
        return response(service.update(new UpdateCommand(request.id(), request.fields())));
    }

    @Override
    public DeleteResponse delete(DeleteRequest request) {
        return new DeleteResponse(service.delete(new DeleteCommand(request.id())).id());
    }

    private static RowResponse response(Row row) {
        return new RowResponse(row.id(), row.ownerId(), row.departmentId(), row.updatedAt(), row.editable(),
                row.deletable(), row.values(), row.visibleFields());
    }
}`);

  source('apiimpl.resource', model + 'Controller', `
import ${api}.ResourceMessages.*;
import ${api}.${pkg}.${model}Api;
import ${web}.ApiEnvelope;
import ${web}.RequiresPermission;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/resources/${id}")
public class ${model}Controller {
    private final ${model}Api api;

    public ${model}Controller(${model}Api api) {
        this.api = api;
    }

    @GetMapping
    @RequiresPermission("${id}.read")
    public ApiEnvelope<List<RowResponse>> list() {
        return ApiEnvelope.ok(api.list(new ListRequest()).items());
    }

    @GetMapping("/{id}")
    @RequiresPermission("${id}.read")
    public ApiEnvelope<RowResponse> get(@PathVariable("id") UUID id) {
        return ApiEnvelope.ok(api.get(new GetRequest(id)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("${id}.create")
    public ApiEnvelope<RowResponse> create(@RequestBody Map<String, Object> fields) {
        return ApiEnvelope.ok(api.create(new CreateRequest(fields)));
    }

    @PutMapping("/{id}")
    @RequiresPermission("${id}.update")
    public ApiEnvelope<RowResponse> update(@PathVariable("id") UUID id, @RequestBody Map<String, Object> fields) {
        return ApiEnvelope.ok(api.update(new UpdateRequest(id, fields)));
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("${id}.delete")
    public ApiEnvelope<Void> delete(@PathVariable("id") UUID id) {
        api.delete(new DeleteRequest(id));
        return ApiEnvelope.ok(null);
    }
}`);

  renderMapper({ model, entity, id, pkg, fields, source, base, infra, repository, imports });

  const bean = model[0].toLowerCase() + model.slice(1);
  source('server.resource', model + 'Configuration', `
import ${api}.${pkg}.${model}Api;
import ${abi}.${pkg}.${model}ApiImpl;
import ${services}.${pkg}.${app};
import ${services}.impl.${pkg}.${app}Impl;
import ${repository}.${pkg}.${model}Repository;
import ${infra}.${pkg}.${model}Mapper;
import ${infra}.${pkg}.MyBatis${model}Repository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ${model}Configuration {
    @Bean
    ${model}Repository ${bean}Repository(${model}Mapper mapper) {
        return new MyBatis${model}Repository(mapper);
    }

    @Bean
    ${app} ${bean}Service(${model}Repository repository) {
        return new ${app}Impl(repository);
    }

    @Bean
    ${model}Api ${bean}Api(${app} service) {
        return new ${model}ApiImpl(service);
    }
}`);
}

export function renderJava(manifest) {
  const files = {};
  for (const resource of manifest.resources ?? []) renderResource(manifest.package.group, resource, files);
  return files;
}
