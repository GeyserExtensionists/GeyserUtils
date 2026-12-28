package me.zimzaza4.geyserutils.common.manager;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.cfg.MapperConfig;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.jsontype.PolymorphicTypeValidator;
import com.fasterxml.jackson.databind.module.SimpleModule;
import me.zimzaza4.geyserutils.common.packet.CustomPayloadPacket;
import me.zimzaza4.geyserutils.common.packet.NpcFormResponseCustomPayloadPacket;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

public class PacketManager {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            // Packet subclasses
            "me.zimzaza4.geyserutils.common.packet.AnimateEntityCustomPayloadPacket",
            "me.zimzaza4.geyserutils.common.packet.BundlePacket",
            "me.zimzaza4.geyserutils.common.packet.CameraInstructionCustomPayloadPacket",
            "me.zimzaza4.geyserutils.common.packet.CameraLockCustomPayloadPacket",
            "me.zimzaza4.geyserutils.common.packet.CameraShakeCustomPayloadPacket",
            "me.zimzaza4.geyserutils.common.packet.CustomEntityDataPacket",
            "me.zimzaza4.geyserutils.common.packet.CustomEntityPacket",
            "me.zimzaza4.geyserutils.common.packet.CustomParticleEffectPayloadPacket",
            "me.zimzaza4.geyserutils.common.packet.CustomSkinPayloadPacket",
            "me.zimzaza4.geyserutils.common.packet.EntityPropertyPacket",
            "me.zimzaza4.geyserutils.common.packet.EntityPropertyRegisterPacket",
            "me.zimzaza4.geyserutils.common.packet.NpcDialogueFormDataCustomPayloadPacket",
            "me.zimzaza4.geyserutils.common.packet.NpcFormResponseCustomPayloadPacket",
            // Domain types
            "me.zimzaza4.geyserutils.common.camera.instruction.ClearInstruction",
            "me.zimzaza4.geyserutils.common.camera.instruction.FadeInstruction",
            "me.zimzaza4.geyserutils.common.camera.instruction.SetInstruction",
            "me.zimzaza4.geyserutils.common.camera.data.CameraPreset",
            "me.zimzaza4.geyserutils.common.camera.data.Color",
            "me.zimzaza4.geyserutils.common.camera.data.Ease",
            "me.zimzaza4.geyserutils.common.camera.data.EaseType",
            "me.zimzaza4.geyserutils.common.camera.data.Rot",
            "me.zimzaza4.geyserutils.common.camera.data.Time",
            "me.zimzaza4.geyserutils.common.form.element.NpcDialogueButton",
            "me.zimzaza4.geyserutils.common.form.element.NpcDialogueButton$ButtonMode",
            "me.zimzaza4.geyserutils.common.particle.CustomParticle",
            "me.zimzaza4.geyserutils.common.util.Pos",
            // Allowed JDK value and list types for wire compatibility
            "java.lang.Boolean",
            "java.lang.Integer",
            "java.lang.Float",
            "java.lang.String",
            "java.lang.Class",
            "java.util.ArrayList",
            "java.util.LinkedList",
            "java.util.Arrays$ArrayList",
            "java.util.Collections$EmptyList",
            "java.util.Collections$SingletonList",
            "java.util.Collections$UnmodifiableList",
            "java.util.Collections$UnmodifiableRandomAccessList",
            "java.util.ImmutableCollections$List0",
            "java.util.ImmutableCollections$List12",
            "java.util.ImmutableCollections$ListN"
    );

    private static final Map<String, Class<?>> ALLOWED_PROPERTY_CLASSES = Map.of(
            Boolean.class.getName(), Boolean.class,
            Float.class.getName(), Float.class,
            Integer.class.getName(), Integer.class
    );

    private static final String NPC_FORM_RESPONSE_CLASS = NpcFormResponseCustomPayloadPacket.class.getName();

    private static final int MAX_NESTING_DEPTH = 20;
    private static final int MAX_STRING_LENGTH = 1_000_000;

    private final ObjectMapper objectMapper;
    private final ObjectMapper plainMapper;

    public PacketManager() {
        JsonFactory jsonFactory = JsonFactory.builder()
                .streamReadConstraints(StreamReadConstraints.builder()
                        .maxNestingDepth(MAX_NESTING_DEPTH)
                        .maxStringLength(MAX_STRING_LENGTH)
                        .build())
                .build();

        PolymorphicTypeValidator ptv = new PolymorphicTypeValidator.Base() {
            @Override
            public Validity validateBaseType(MapperConfig<?> config, JavaType baseType) {
                // Always defer to concrete subtype validation before class loading.
                return Validity.INDETERMINATE;
            }

            @Override
            public Validity validateSubClassName(MapperConfig<?> config, JavaType baseType, String subClassName) {
                return ALLOWED_TYPES.contains(subClassName) ? Validity.ALLOWED : Validity.DENIED;
            }

            @Override
            public Validity validateSubType(MapperConfig<?> config, JavaType baseType, JavaType subType) {
                return ALLOWED_TYPES.contains(subType.getRawClass().getName()) ? Validity.ALLOWED : Validity.DENIED;
            }
        };

        SimpleModule restrictedClassModule = new SimpleModule();
        restrictedClassModule.addDeserializer(Class.class, new JsonDeserializer<Class<?>>() {
            @Override
            public Class<?> deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                String name = p.getValueAsString();
                Class<?> allowed = name == null ? null : ALLOWED_PROPERTY_CLASSES.get(name);
                if (allowed == null) {
                    throw InvalidFormatException.from(p, "Disallowed property class type", name, Class.class);
                }
                return allowed;
            }
        });

        objectMapper = new ObjectMapper(jsonFactory);
        objectMapper.registerModule(restrictedClassModule);
        objectMapper.activateDefaultTyping(ptv, ObjectMapper.DefaultTyping.EVERYTHING, JsonTypeInfo.As.PROPERTY);
        objectMapper.setVisibility(PropertyAccessor.FIELD, JsonAutoDetect.Visibility.ANY);

        plainMapper = new ObjectMapper(jsonFactory);
    }

    public byte[] encodePacket(CustomPayloadPacket packet) {
        try {
            return objectMapper.writeValueAsBytes(packet);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    public CustomPayloadPacket decodePacket(byte[] bytes) {
        try {
            return objectMapper.readValue(bytes, CustomPayloadPacket.class);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Strictly decodes an incoming client {@link NpcFormResponseCustomPayloadPacket}
     * without polymorphic typing. Returns {@code null} for any malformed or unexpected payload.
     */
    public NpcFormResponseCustomPayloadPacket decodeNpcFormResponse(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        try {
            JsonNode root = plainMapper.readTree(bytes);
            if (root == null || !root.isObject()) {
                return null;
            }

            Iterator<String> fieldNames = root.fieldNames();
            while (fieldNames.hasNext()) {
                String field = fieldNames.next();
                if (!"@class".equals(field) && !"formId".equals(field) && !"buttonId".equals(field)) {
                    return null;
                }
            }

            JsonNode classNode = root.get("@class");
            if (classNode != null) {
                if (!classNode.isTextual() || !NPC_FORM_RESPONSE_CLASS.equals(classNode.asText())) {
                    return null;
                }
            }

            JsonNode formIdNode = root.get("formId");
            if (formIdNode == null || !formIdNode.isTextual()) {
                return null;
            }

            JsonNode buttonIdNode = root.get("buttonId");
            if (buttonIdNode == null || !buttonIdNode.isIntegralNumber() || !buttonIdNode.canConvertToInt()) {
                return null;
            }

            return new NpcFormResponseCustomPayloadPacket(formIdNode.asText(), buttonIdNode.asInt());
        } catch (IOException e) {
            return null;
        }
    }
}
