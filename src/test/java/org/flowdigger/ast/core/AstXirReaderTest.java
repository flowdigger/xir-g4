package org.flowdigger.ast.core;

import org.flowdigger.ast.core.model.AstClass;
import org.flowdigger.ast.core.model.AstInheritance;
import org.flowdigger.ast.core.model.AstModel;
import org.flowdigger.ast.core.model.AstRelation;
import org.flowdigger.ast.core.model.Cardinality;
import org.flowdigger.ast.core.model.RelationKind;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AstXirReaderTest {
    @Test
    void readsSequenceAndPreservesListMultiplicity() throws IOException {
        String input = """
                (?xdm)
                (class name=A)
                (class name=A)
                (rel cardinality=+ target=B role=r source=A)
                (rel source=A role=r target=B cardinality=+)
                (ref source=B role=r target=A cardinality=?)
                (isa child=B parent=A)
                (isa child=B parent=A)
                """;
        AstRelation rel = new AstRelation("A", "r", "B", Cardinality.PLUS, RelationKind.REL);
        AstInheritance isa = new AstInheritance("B", "A");
        assertEquals(new AstModel(Set.of(new AstClass("A")), List.of(rel, rel,
                        new AstRelation("B", "r", "A", Cardinality.OPTIONAL, RelationKind.REF)),
                        List.of(isa, isa)),
                new AstXirReader().read(new StringReader(input)));
        assertEquals(new AstModel(Set.of(), List.of(), List.of()),
                new AstXirReader().read(new StringReader("(?xdm)")));
    }

    @Test
    void rejectsUnsupportedContentAndInvalidRecords() {
        List<String> invalid = List.of(
                "(class name=A)",
                "(?xdm) (class A)",
                "(?xdm) (rel A role B 1)",
                "(?xdm) (class)",
                "(?xdm) (class name=A extra=x)",
                "(?xdm) (class name=A name=B)",
                "(?xdm) (rel source=A role=r target=B cardinality=invalid)",
                "(?xdm) (unknown name=A)",
                "(?xdm) (class name=A (class name=B))",
                "(?xdm) (class xmlns=urn:test name=A)",
                "(?xdm) (class xmlns:x=urn:test x:name=A)",
                "(?xdm) (!comment)",
                "(?xdm) (?pi data)",
                "(?xdm) value",
                "(?xdm) {key=value}",
                "(?xdm) [value]",
                "(?xdm) (. (class name=A))",
                "(?xdm) (class name=\"unterminated)");
        for (String input : invalid) {
            assertThrows(IOException.class, () -> new AstXirReader().read(new StringReader(input)), input);
        }
        IOException legacy = assertThrows(IOException.class,
                () -> new AstXirReader().read(new StringReader("(?xdm) (class A)")));
        assertTrue(legacy.getMessage().contains("legacy positional"));
    }

    @Test
    void leavesReaderOpenAndPropagatesFailures() throws IOException {
        class TrackingReader extends StringReader {
            boolean closed;
            TrackingReader(String input) { super(input); }
            @Override public void close() { closed = true; super.close(); }
        }
        TrackingReader reader = new TrackingReader("(?xdm)");
        new AstXirReader().read(reader);
        assertFalse(reader.closed);
        assertThrows(NullPointerException.class, () -> new AstXirReader().read(null));

        try (Reader failing = new Reader() {
            @Override public int read(char[] chars, int offset, int length) throws IOException {
                throw new IOException("read failed");
            }
            @Override public void close() { }
        }) {
            IOException error = assertThrows(IOException.class, () -> new AstXirReader().read(failing));
            assertTrue(error.getMessage().contains("read failed"));
        }
    }
}
