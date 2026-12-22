# DivKit API Generator

The script takes a JSON schema at the input and generates the code of objects described in the schema based on it and the config.

## Config format:

```json
{
	"lang": "[kotlin|kotlinDsl|swift|typescript|python|documentation]",
	"header": [
		"// Header of every generated file. Generated code. Do not modify.",
		"import some.lib",
		"import other.lib",
		"",
		""
	]
}
```

`header` and `serializersHeader` accept either a string or a list of strings. List entries
are joined with `\n`; use empty entries for blank lines and a final empty entry for
a trailing newline. Existing string values are used unchanged. Omitted or empty headers
produce no header.

## Commands

### Kotlin parser-only generation

Set `generateModels` to `false` and `generateSerializers` to `true` to emit
only `*JsonParser` files and `JsonParserComponent`. The parsers reuse existing
models, templates, and enums. The configuration's `header` must select the
parser package and import the corresponding models, serialization contracts,
and parser helpers.

#### Legacy Android `div2` models

```json
{
  "lang": "kotlin",
  "generateModels": false,
  "generateSerializers": true,
  "multiplatform": false
}
```

The default `multiplatform: false` uses `org.json.JSONObject` for the parser API
and Android model field types such as `Uri`, `JSONObject`, and `JSONArray`.

#### Kotlin Multiplatform `model` module

```json
{
  "lang": "kotlin",
  "generateModels": false,
  "generateSerializers": true,
  "multiplatform": true
}
```

`multiplatform: true` targets the `com.yandex.div.model` classes and uses
`Url`, `Color`, `JsonObject`, and `JsonArray` from `:core`.
The generated parsers use `ANY_TO_URL_REFERENCE` and `TYPE_HELPER_URL_REFERENCE` from
`com.yandex.div.model.value.json` in `:model`.
The `ANY_TO_JSON_OBJECT` and `ANY_TO_JSON_ARRAY` helpers are in `:parser-json`.
See `client/android/parser-json/parser-generator-config.json` for the complete configuration.
Set `errorsCollectors` in both the parser and model configurations to keep
recoverable parsing errors on the models named in that option. The parsers also
report these errors through the configured logger.
Set `rawUrlVariables` in both configurations for URL variable models that accept
raw URL references in string assignments after JSON deserialization.

### Android external objects

`external_object: true` marks an arbitrary JSON object (`additionalProperties: true`)
in the schema. It applies to the Android `div-data` parser and models; KMP generation
is unchanged. Android models keep the `JSONObject` property and add a nullable
`ExternalObject` field alongside it: `externalCustomProps` or `externalParams`.
Template properties retain their original types.
Marked fields must explicitly set `supports_expressions: false`.

Register a matcher and deserializer with `DivKitJsonParser.Builder.externalObjectParser`.
The handler runs when the concrete parent model is parsed, including template resolution.
In Kotlin, `getParsedSafely<Model>()` returns `Result<Model>`. Parsing errors and type mismatches are returned as failures.
Java callers can use `getParsedOrThrow(Model.class)`: it returns the value or throws the error.
Only the original JSON properties are serialized. Registrations belong to the parser
and are checked in order. Without a matching handler, the external field is null.
Handlers run synchronously on the calling thread, possibly concurrently. Source JSON must
remain read-only. Return immutable models with value-based `equals/hashCode`,
so equal results can reuse views. DivKit compares sources using `JSONObject.equals()`
(identity for a standard `JSONObject`). For equal sources, successful results are
compared by value and all failures are equal.

Use the configured parser for both `deserializeData` and `deserializePatch`.
`DivData(environment, json)`, built-in patch downloaders and `DivDataRepository` do not inherit
its registrations; they retain raw JSON for the adapter's fallback. Direct model construction
and `copy()` do not invoke handlers. By default, `copy()` reuses the prepared result only
if the source JSON is the same instance and the field named by
`codegen.kotlin.external_object_copy_key` is unchanged (`custom_type` for `DivCustom`,
`id` for `DivExtension`). If you pass `externalCustomProps` or `externalParams` explicitly,
`copy()` checks only the JSON reference. Make sure the result matches the new type or ID.

`DivCustom` and `DivExtension` keep
their original constructor and `copy()` signatures. Kotlin callable references such
as `::DivExtension` need an expected function type to select an overload.

For Rive, call `DivKitJsonParser.Builder.withRivePropsParser()` before `build()`.

### Kotlin Multiplatform models

With `generateModels` enabled, `multiplatform` generates models and templates for
Kotlin Multiplatform code:

```json
{
  "lang": "kotlin",
  "multiplatform": true,
  "generateSerialization": false
}
```

- It requires `generateSerialization: false`; models and templates have no JSON entry points.
- Models don't implement `Hashable` and have no resolver-based `equals`, so `generateEquality` isn't supported.
- Colors, URLs, dictionaries and raw arrays use `Color`, `Url`, `JsonObject` and `JsonArray` from `:core`.
- Templates implement `Template<Model>` and are generated without serialization. The `header` must
  import the template interface under that name: `import com.yandex.div.model.entity.EntityTemplate as Template`.
- Declarations have explicit visibility and types, as required by the explicit API mode.

See `client/android/model/model-generator-config.json` for the complete configuration.

### Documentation table of contents

The documentation generator writes one Markdown page per schema to `<output>/<lang>/`. By default it also
writes a flat `<output>/toc.yaml`. With the `toc` option it writes a grouped `<output>/toc.<lang>.yaml`
for every language instead:

```json
{
  "lang": "documentation",
  "toc": "documentation_toc.json"
}
```

The path is resolved relative to the config file. The TOC config has a `root` group node, a list of
`helpers` (pages that stay `hidden: true`) and an optional free-text `comment`. A node is a page name, a page node
(`{"page": "div-size", "name": {"ru": "...", "en": "..."}, "items": [...]}`, `name` is optional) or a group
node (`{"name": {"ru": "...", "en": "..."}, "items": [...], "expanded": true}`). `"any_of": "<schema>"`
appends the members of that `anyOf` schema that are not placed anywhere else, in alphabetical order.
Generation fails if a page is in no group and not in `helpers`, if a page is placed twice, or if a
configured name has no schema.

### Build

Setup environment:
```shell
pip install -r dev_requirements.txt
```

Run generator:
```shell
python3 -m api_generator -c /config/file/name.json -s /path/to/schema -o /output/path [--checkhash] [--savehash]
```

```shell
./api_generator.sh /config/file/name.json /path/to/schema /output/path [--checkhash] [--savehash]
```
- `--checkhash` Check the hash files in the output directory before generating
- `--savehash` Save the hash files of the generator, config and schema to the output directory

Run tests:
```shell
python3 -m pytest
```

### With ya make

Build:
```shell
ya make
```

Run generator:
```shell
./api_generator_script -c /config/file/name.json -s /path/to/schema -o /output/path [--checkhash] [--savehash]
```

- `--checkhash` Check the hash files in the output directory before generating
- `--savehash` Save the hash files of the generator, config and schema to the output directory

Run tests:
```shell
ya make -t
```
