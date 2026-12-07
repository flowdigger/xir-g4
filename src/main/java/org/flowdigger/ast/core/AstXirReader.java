package org.flowdigger.ast.core;

import org.flowdigger.ast.core.model.AstClass;
import org.flowdigger.ast.core.model.AstInheritance;
import org.flowdigger.ast.core.model.AstModel;
import org.flowdigger.ast.core.model.AstRelation;
import org.flowdigger.ast.core.model.Cardinality;
import org.flowdigger.ast.core.model.RelationKind;
import org.flowdigger.xir.Xir1Parser;
import org.flowdigger.xir.XirName;
import org.flowdigger.xir.XirReceiver;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Reads the attribute-based AST representation from an XIR 1 XDM sequence.
 */
public final class AstXirReader {
    /**
     * Reads an AST model without closing the supplied reader.
     * @throws IOException if the input is invalid or reading fails
     */
    public AstModel read(final Reader reader) throws IOException {
        Objects.requireNonNull(reader, "reader");
        ModelReceiver receiver = new ModelReceiver();
        new Xir1Parser().parse(reader, receiver);
        return new AstModel(receiver.classes, receiver.relations, receiver.inheritances);
    }

    private static final class ModelReceiver implements XirReceiver {
        private final Set<AstClass> classes = new HashSet<>();
        private final List<AstRelation> relations = new ArrayList<>();
        private final List<AstInheritance> inheritances = new ArrayList<>();
        private final Map<String, String> attributes = new HashMap<>();
        private String record;

        @Override public void startSequence() { }
        @Override public void endSequence() { }
        @Override public void startDocument() throws IOException {
            throw invalid("Expected an XDM sequence beginning with (?xdm)");
        }
        @Override public void endDocument() throws IOException { throw unexpected("document"); }

        @Override public void startElement(final XirName name) throws IOException {
            if (record != null) {
                throw invalid("Nested elements are not allowed in AST records");
            }
            requireUnqualified(name);
            record = name.localName();
            if (!Set.of("class", "rel", "ref", "isa").contains(record)) {
                throw invalid("Unknown AST record: " + record);
            }
            attributes.clear();
        }

        @Override public void namespace(final String prefix, final String uri) throws IOException {
            throw unexpected("namespace declaration");
        }

        @Override public void attribute(final XirName name, final String value) throws IOException {
            requireUnqualified(name);
            if (attributes.putIfAbsent(name.localName(), value) != null) {
                throw invalid("Duplicate attribute: " + name.localName());
            }
        }

        @Override public void text(final String value) throws IOException {
            throw invalid("AST records require attributes; legacy positional content is not supported");
        }

        @Override public void endElement() throws IOException {
            switch (record) {
                case "class" -> {
                    requireAttributes("name");
                    classes.add(new AstClass(attributes.get("name")));
                }
                case "rel", "ref" -> {
                    requireAttributes("source", "role", "target", "cardinality");
                    relations.add(new AstRelation(attributes.get("source"), attributes.get("role"),
                            attributes.get("target"), cardinality(attributes.get("cardinality")),
                            record.equals("ref") ? RelationKind.REF : RelationKind.REL));
                }
                case "isa" -> {
                    requireAttributes("child", "parent");
                    inheritances.add(new AstInheritance(attributes.get("child"), attributes.get("parent")));
                }
                default -> throw invalid("Unexpected end of AST record");
            }
            record = null;
        }

        private void requireAttributes(final String... names) throws IOException {
            Set<String> expected = Set.of(names);
            if (!attributes.keySet().equals(expected)) {
                Set<String> missing = new TreeSet<>(expected);
                missing.removeAll(attributes.keySet());
                Set<String> unknown = new TreeSet<>(attributes.keySet());
                unknown.removeAll(expected);
                throw invalid("Invalid " + record + " attributes; missing " + missing + ", unknown " + unknown
                        + ". Legacy positional records are not supported");
            }
        }

        private static Cardinality cardinality(final String symbol) throws IOException {
            for (Cardinality value : Cardinality.values()) {
                if (value.symbol().equals(symbol)) {
                    return value;
                }
            }
            throw invalid("Invalid cardinality: " + symbol);
        }

        private static void requireUnqualified(final XirName name) throws IOException {
            if (!name.namespaceUri().isEmpty() || !name.prefix().isEmpty()) {
                throw invalid("Namespaced AST names are not supported: " + name.qualifiedName());
            }
        }

        @Override public void comment(final String value) throws IOException { throw unexpected("comment"); }
        @Override public void processingInstruction(final String target, final String data) throws IOException {
            throw unexpected("processing instruction");
        }
        @Override public void atomic(final String value) throws IOException { throw unexpected("atomic value"); }
        @Override public void startMap() throws IOException { throw unexpected("map"); }
        @Override public void mapKey(final String key) throws IOException { throw unexpected("map key"); }
        @Override public void startMapValue() throws IOException { throw unexpected("map value"); }
        @Override public void endMapValue() throws IOException { throw unexpected("map value"); }
        @Override public void endMap() throws IOException { throw unexpected("map"); }
        @Override public void startArray() throws IOException { throw unexpected("array"); }
        @Override public void startArrayMember() throws IOException { throw unexpected("array member"); }
        @Override public void endArrayMember() throws IOException { throw unexpected("array member"); }
        @Override public void endArray() throws IOException { throw unexpected("array"); }

        private static IOException unexpected(final String content) {
            return invalid("Unexpected " + content + " in AST sequence");
        }

        private static IOException invalid(final String message) {
            return new IOException(message);
        }
    }
}
