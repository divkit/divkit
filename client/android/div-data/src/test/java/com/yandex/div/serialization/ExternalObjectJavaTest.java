package com.yandex.div.serialization;

import com.yandex.div.core.annotations.ExperimentalApi;
import com.yandex.div.json.expressions.Expression;
import com.yandex.div2.DivCustom;
import com.yandex.div2.DivData;
import com.yandex.div2.DivExtension;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import kotlin.OptIn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

@OptIn(markerClass = ExperimentalApi.class)
public class ExternalObjectJavaTest {

    private final ExternalObjectMatcher<Integer> matcher = (parser, parent, key, source) ->
            parent instanceof DivCustom && "ad".equals(((DivCustom) parent).customType)
                    && "custom_props".equals(key);

    @Test
    public void existingConstructorAndCopyRemainAvailable() {
        JSONObject params = new JSONObject();
        DivExtension original = new DivExtension("original", Expression.constant(true), params);
        DivExtension copy = original.copy("copy", original.isEnabled, original.params);

        assertEquals("copy", copy.id);
        assertSame(params, copy.params);
        assertNull(copy.externalParams);
    }

    @Test
    public void boxesPrimitiveTypeAndRejectsWrongType() throws Exception {
        ExternalObject props = parseProps(new DivKitJsonParser.Builder()
                .externalObjectParser(matcher, (context, source) -> source.optInt("value")));

        assertEquals(Integer.valueOf(42), props.getParsedOrThrow(int.class));
        assertThrows(ClassCastException.class, () -> props.getParsedOrThrow(String.class));
    }

    @Test
    public void throwsOriginalParsingError() throws JSONException {
        IllegalArgumentException failure = new IllegalArgumentException("Invalid props");
        ExternalObject props = parseProps(new DivKitJsonParser.Builder()
                .logger(error -> {})
                .externalObjectParser(matcher, (context, source) -> {
                    throw failure;
                }));

        assertSame(failure, assertThrows(IllegalArgumentException.class, () -> props.getParsedOrThrow(Integer.class)));
    }

    private ExternalObject parseProps(DivKitJsonParser.Builder builder) throws JSONException {
        DivData data = builder.build().deserializeData(new JSONObject(
                "{\"log_id\":\"test\",\"states\":[{\"state_id\":0,\"div\":{" +
                "\"type\":\"custom\",\"custom_type\":\"ad\",\"custom_props\":{\"value\":42}}}]}"
        ));
        DivCustom custom = (DivCustom) data.states.get(0).div.value();
        assertEquals(42, custom.customProps.getInt("value"));
        return custom.externalCustomProps;
    }
}
