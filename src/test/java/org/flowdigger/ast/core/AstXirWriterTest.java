package org.flowdigger.ast.core;

import org.flowdigger.ast.core.model.AstClass;
import org.flowdigger.ast.core.model.AstInheritance;
import org.flowdigger.ast.core.model.AstModel;
import org.flowdigger.ast.core.model.AstRelation;
import org.flowdigger.ast.core.model.Cardinality;
import org.flowdigger.ast.core.model.RelationKind;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.Writer;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AstXirWriterTest {
    @Test
    void writesDeterministicAttributeRecords() {
        AstRelation one = new AstRelation("A", "role", "B", Cardinality.ONE, RelationKind.REL);
        AstRelation many = new AstRelation("A", "role", "B", Cardinality.STAR, RelationKind.REL);
        AstRelation ref = new AstRelation("A", "role", "B", Cardinality.ONE, RelationKind.REF);
        AstModel first = new AstModel(Set.of(new AstClass("Z"), new AstClass("A")),
                List.of(one, many, ref), List.of(new AstInheritance("Z", "A"), new AstInheritance("A", "Z")));
        AstModel second = new AstModel(first.classes(), List.of(ref, many, one),
                List.of(new AstInheritance("A", "Z"), new AstInheritance("Z", "A")));

        assertEquals("""
                (?xdm)
                (class name=A)
                (class name=Z)
                (ref source=A role=role target=B cardinality=1)
                (rel source=A role=role target=B cardinality=*)
                (rel source=A role=role target=B cardinality=1)
                (isa child=A parent=Z)
                (isa child=Z parent=A)
                """, new AstXirWriter().write(first));
        assertEquals(new AstXirWriter().write(first), new AstXirWriter().write(second));
    }

    @Test
    void writesEmptySequenceAndRejectsNulls() {
        AstXirWriter writer = new AstXirWriter();
        assertEquals("(?xdm)\n", writer.write(new AstModel(Set.of(), List.of(), List.of())));
        assertThrows(NullPointerException.class, () -> writer.write(null));
        assertThrows(NullPointerException.class,
                () -> writer.write(new AstModel(Set.of(), List.of(), List.of()), null));
        AstRelation invalid = new AstRelation("A", "role", "B", Cardinality.ONE, null);
        assertThrows(NullPointerException.class,
                () -> writer.write(new AstModel(Set.of(), List.of(invalid), List.of())));
    }

    @Test
    void roundTripsTrickyValuesAndAllCardinalities() throws IOException {
        List<String> values = List.of("", "A B", "path\\name", "quote\"name", "line\nbreak",
                "name=value", "close)", "1=2", "https://x/?a=b", "ns:name=value",
                "a\u0301=value", "'leading", "a\u00a0b", "é");
        Set<AstClass> classes = values.stream().map(AstClass::new)
                .collect(java.util.stream.Collectors.toSet());
        List<AstRelation> relations = List.of(
                new AstRelation("", "role space", "path\\name", Cardinality.ONE, RelationKind.REF),
                new AstRelation("A B", "name=value", "line\nbreak", Cardinality.OPTIONAL, RelationKind.REL),
                new AstRelation("close)", "'leading", "quote\"name", Cardinality.STAR, RelationKind.REL),
                new AstRelation("é", "a\u00a0b", "", Cardinality.PLUS, RelationKind.REF));
        List<AstInheritance> inheritances = List.of(new AstInheritance("quote\"name", "line\nbreak"));
        AstModel model = new AstModel(classes, relations, inheritances);

        AstModel result = new AstXirReader().read(new StringReader(new AstXirWriter().write(model)));
        assertEquals(model.classes(), result.classes());
        assertEquals(model.relations(), result.relations());
        assertEquals(model.inheritances(), result.inheritances());
    }

    @Test
    void leavesWriterOpenAndPropagatesFailures() throws IOException {
        class TrackingWriter extends StringWriter {
            boolean closed;
            @Override public void close() { closed = true; }
        }
        TrackingWriter writer = new TrackingWriter();
        new AstXirWriter().write(new AstModel(Set.of(), List.of(), List.of()), writer);
        assertFalse(writer.closed);
        assertEquals("(?xdm)\n", writer.toString());

        try (Writer failing = new Writer() {
            @Override public void write(char[] chars, int offset, int length) throws IOException {
                throw new IOException("write failed");
            }
            @Override public void flush() { }
            @Override public void close() { }
        }) {
            IOException error = assertThrows(IOException.class,
                    () -> new AstXirWriter().write(new AstModel(Set.of(), List.of(), List.of()), failing));
            assertTrue(error.getMessage().contains("write failed"));
        }
    }
}
