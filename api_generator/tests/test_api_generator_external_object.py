import json

import pytest

try:
    from divkit.public.api_generator.api_generator.config import Config
    from divkit.public.api_generator.api_generator.generator import generate_api
except ModuleNotFoundError:
    from api_generator.config import Config
    from api_generator.generator import generate_api


def generate(tmp_path, external=True, **options):
    field = {'type': 'object', 'additionalProperties': True,
             'supports_expressions': False, 'external_object': external}
    return generate_with_field(tmp_path, field, **options)


def generate_with_field(tmp_path, field, **options):
    schema = tmp_path / 'schema'
    schema.mkdir()
    (schema / 'example.json').write_text(json.dumps({
        'type': 'object',
        'properties': {
            'payload': field,
            'other': {'type': 'object', 'additionalProperties': True, 'supports_expressions': False},
        },
        'required': ['payload'],
    }))
    config_path = tmp_path / 'config.json'
    config_path.write_text(json.dumps(dict(lang='kotlin', generateSerializers=True,
                                           header='package generated', **options)))
    output = tmp_path / 'generated'
    config = Config(None, str(config_path), str(schema), str(output))
    generate_api(config, check_hash_files=False, save_hash_files=False)
    return {file.name: file.read_text() for file in output.glob('*.kt')}


def assert_contains(files, name, *snippets):
    for snippet in snippets:
        assert snippet in files[name], f'{name} does not contain {snippet!r}'


@pytest.mark.parametrize('generate_models', [True, False])
def test_external_objects_are_prepared_only_on_resolved_models(tmp_path, generate_models):
    files = generate(tmp_path, generateModels=generate_models)
    parser = files['ExampleJsonParser.kt']
    entity_parser, template_parser = parser.split('class TemplateParserImpl', 1)
    template_parser, template_resolver = template_parser.split('class TemplateResolverImpl', 1)
    entity_deserializer = entity_parser.split('override fun serialize', 1)[0]
    hook = 'component.externalObjectParsers.parse(context, parent, "payload", parent.payload)'
    assert entity_deserializer.count(hook) == 1
    assert template_resolver.count(hook) == 1
    assert hook not in template_parser
    assert '"other", parent.other' not in parser


def test_external_fields_keep_raw_json_and_templates(tmp_path):
    files = generate(tmp_path)
    assert_contains(
        files, 'Example.kt',
        'val payload: JSONObject',
        'val externalPayload: ExternalObject?',
        'val other: JSONObject?',
    )
    assert 'ExternalObject' not in files['ExampleTemplate.kt']


def test_external_objects_support_parser_only_generation(tmp_path):
    files = generate(tmp_path, generateModels=False)
    assert 'ExampleJsonParser.kt' in files
    assert 'Example.kt' not in files
    assert 'ExampleTemplate.kt' not in files


def test_unmarked_objects_keep_json_type_and_no_registry(tmp_path):
    files = generate(tmp_path, external=False)
    assert 'val payload: JSONObject' in files['Example.kt']
    assert all('ExternalObject' not in source for source in files.values())


def test_external_object_flag_must_be_boolean(tmp_path):
    with pytest.raises(ValueError, match='external_object must be a boolean'):
        generate(tmp_path, external='true')


@pytest.mark.parametrize('expression_options', [
    pytest.param({'supports_expressions': True}, id='enabled'),
    pytest.param({}, id='omitted'),
    pytest.param({'supports_expressions': None}, id='null'),
    pytest.param({'supports_expressions': 0}, id='zero'),
    pytest.param({'supports_expressions': ''}, id='empty-string'),
])
def test_external_objects_require_disabled_expressions(tmp_path, expression_options):
    field = {'type': 'object', 'additionalProperties': True, 'external_object': True, **expression_options}
    with pytest.raises(ValueError, match='external_object requires supports_expressions: false'):
        generate_with_field(tmp_path, field)


def test_external_fields_preserve_constructor_and_copy_signatures(tmp_path):
    files = generate(tmp_path)
    model = files['Example.kt']
    assert 'DeprecationLevel.HIDDEN' not in model
    assert model.count('externalPayload: ExternalObject?,') == 2
    assert model.count('fun copy(') == 2
    assert_contains(
        files, 'Example.kt',
        'payload: JSONObject,\n    externalPayload: ExternalObject?,',
        'payload: JSONObject,\n    ) : this(',
        'payload: JSONObject = this.payload,\n    ) = Example(',
        'externalPayload = this.externalPayload',
    )


def test_external_object_copies_preserve_parsing_errors(tmp_path):
    files = generate(tmp_path, errorsCollectors=['example'])
    _, explicit, inherited = files['Example.kt'].split('fun copy(')
    for overload in (explicit, inherited):
        assert 'parsingErrors = this.parsingErrors' in overload


def test_external_fields_participate_in_equality_and_hash(tmp_path):
    files = generate(tmp_path, generateEquality=True)
    assert_contains(
        files, 'Example.kt',
        'externalPayload == other.externalPayload',
        '(externalPayload?.hashCode() ?: 0)',
    )


def test_external_object_flag_does_not_change_multiplatform_parsers(tmp_path):
    files = generate(tmp_path, multiplatform=True, generateModels=False)
    assert all('ExternalObject' not in source and 'externalObjectParsers' not in source for source in files.values())
    assert 'ANY_TO_JSON_OBJECT' in files['ExampleJsonParser.kt']
