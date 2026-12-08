from __future__ import annotations
from typing import Text, List, Optional, Union
import json
from enum import Enum, auto
from .utils import sha256_file, sha256_dir, sha256_text, print_warning
import os


class Platform(str, Enum):
    ANDROID = 'android'
    IOS = 'ios'
    WEB = 'web'


class GeneratedLanguage(str, Enum):
    SWIFT = 'swift'
    KOTLIN = 'kotlin'
    KOTLIN_DSL = 'kotlinDsl'
    TYPE_SCRIPT = 'typescript'
    PYTHON = 'python'
    DIVAN = 'divan'
    DOCUMENTATION = 'documentation'
    DART = 'dart'


TEMPLATE_SUFFIX = '_template'
SERIALIZER_SUFFIX = '_json_parser'


class GenerationMode(Enum):
    NORMAL_WITH_TEMPLATES = auto()
    NORMAL_WITHOUT_TEMPLATES = auto()
    TEMPLATE = auto()
    SERIALIZER = auto()

    @property
    def is_template(self) -> bool:
        return self is GenerationMode.TEMPLATE

    @property
    def is_serializer(self) -> bool:
        return self is GenerationMode.SERIALIZER

    @property
    def name_suffix(self) -> str:
        if self in [GenerationMode.NORMAL_WITH_TEMPLATES, GenerationMode.NORMAL_WITHOUT_TEMPLATES]:
            return ''
        if self is GenerationMode.SERIALIZER:
            return SERIALIZER_SUFFIX
        elif self is GenerationMode.TEMPLATE:
            return TEMPLATE_SUFFIX

    def protocol_name(self, lang: GeneratedLanguage, name: str, multiplatform: bool = False) -> Optional[str]:
        if self.is_template:
            if lang is GeneratedLanguage.SWIFT:
                return 'TemplateValue'
            if multiplatform:
                return f'Template<{name}>'
            return f'JsonTemplate<{name}>'
        return None


class Config:
    class KotlinAnnotations:
        def __init__(self, dictionary):
            self.classes: List[str] = dictionary.get('classes') or []
            self.constructors: List[str] = dictionary.get('constructors') or []
            self.top_level_definitions: List[str] = dictionary.get('topLevelDefinitions') or []
            self.internal_api_marker: Optional[str] = dictionary.get('internalApiMarker')

    class GenerationConfig:
        def __init__(self, dictionary):
            self.lang: GeneratedLanguage = GeneratedLanguage(dictionary['lang'])
            self.header: Text = _parse_header(dictionary.get('header'))
            self.serializers_header: Text = _parse_header(dictionary.get('serializersHeader'))
            self.model_package: str = dictionary.get('modelPackage') or ''
            self.errors_collectors: List[str] = dictionary.get('errorsCollectors') or []
            self.raw_url_variables: List[str] = dictionary.get('rawUrlVariables') or []
            self.kotlin_annotations: Config.KotlinAnnotations = Config.KotlinAnnotations(dictionary.get('kotlinAnnotations') or {})
            self.generate_equality: bool = dictionary.get('generateEquality') or False
            self.remove_prefix: str = dictionary.get('removePrefix') or ''
            self.supertype_entities: List[str] = dictionary.get('supertypeEntities') or []
            self.documentation_toc: Optional[str] = dictionary.get('toc')
            if self.documentation_toc is not None and self.lang != GeneratedLanguage.DOCUMENTATION:
                raise NotImplementedError('toc is supported only for documentation')

            self.generate_templates: bool = dictionary.get('generateTemplates', True)
            self.generate_serialization: bool = dictionary.get('generateSerialization', True)

            if ('generateTemplates' in dictionary or 'generateSerialization' in dictionary) and \
                    self.lang not in [GeneratedLanguage.KOTLIN, GeneratedLanguage.SWIFT]:
                raise NotImplementedError('generateTemplates & generateSerialization flags are supported only for '
                                          'Kotlin and Swift languages')

            self.generate_serializers: bool = dictionary.get('generateSerializers', False)
            self.generate_models: bool = dictionary.get('generateModels', True)
            self.multiplatform: bool = dictionary.get('multiplatform', False)

            if self.generate_templates and not self.generate_serialization and not self.multiplatform_models:
                if 'generateTemplates' in dictionary:
                    print_warning('Templates can not be generated without Serialization. '
                                  'Templates will not be generated.')
                self.generate_templates = False

            if self.multiplatform and self.lang != GeneratedLanguage.KOTLIN:
                raise ValueError('Multiplatform mode requires Kotlin')
            if not self.generate_models:
                if self.lang != GeneratedLanguage.KOTLIN or not self.generate_serializers:
                    raise ValueError('Parser-only mode requires Kotlin serializers')
            if self.multiplatform_models and (self.generate_serialization or self.generate_serializers):
                raise ValueError('Multiplatform models require disabled serialization')
            if self.multiplatform_models and self.generate_equality:
                raise ValueError('Multiplatform models do not support equality')

            if ('generateSerializers' in dictionary) and \
                    self.lang != GeneratedLanguage.KOTLIN:
                raise NotImplementedError('generateSerializers flag is supported only for Kotlin language')

        @property
        def multiplatform_models(self) -> bool:
            return self.multiplatform and self.generate_models

    def __init__(self, generator_path: Optional[str], config_path: str, schema_path: str, output_path: str):
        self.schema_path: str = schema_path
        self.output_path: str = output_path
        with open(config_path) as f:
            dictionary = json.loads(f.read())
            f.close()
            self.generation: Config.GenerationConfig = Config.GenerationConfig(dictionary)

        if generator_path:
            self.generator_hash = sha256_dir(generator_path)
            stored_generator_hash = _stored_sha256(os.path.join(output_path, 'generator_hash'))
            self.generator_changed = self.generator_hash != stored_generator_hash
        else:
            self.generator_hash = None
            self.generator_changed = True

        self.config_hash = sha256_file(config_path)
        if self.generation.documentation_toc is not None:
            if not os.path.isabs(self.generation.documentation_toc):
                self.generation.documentation_toc = os.path.join(os.path.dirname(os.path.abspath(config_path)),
                                                                 self.generation.documentation_toc)
            if os.path.isfile(self.generation.documentation_toc):
                self.config_hash = sha256_text(self.config_hash + sha256_file(self.generation.documentation_toc))
        stored_config_hash = _stored_sha256(os.path.join(output_path, 'config_hash'))
        self.config_changed = self.config_hash != stored_config_hash

        self.stored_input_hash = _stored_sha256(os.path.join(output_path, 'input_hash'))
        self.stored_output_hash = _stored_sha256(os.path.join(output_path, 'output_hash'))


def _parse_header(header: Optional[Union[str, List[str]]]) -> str:
    if isinstance(header, list):
        return '\n'.join(header)
    return header or ''


def _stored_sha256(path: str) -> Optional[str]:
    if os.path.exists(path):
        with open(path, "r") as f:
            data = f.read()
            f.close()
            return str(data)
    return None
