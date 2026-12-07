package org.flowdigger.ast.core;

import org.flowdigger.ast.core.model.AstClass;
import org.flowdigger.ast.core.model.AstInheritance;
import org.flowdigger.ast.core.model.AstModel;
import org.flowdigger.ast.core.model.AstRelation;
import org.flowdigger.ast.core.model.Cardinality;
import org.flowdigger.ast.core.model.RelationKind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AstXirWriterTest {

    @Test
    void writesCanonicalXirLines() {
        AstModel astModel = new AstClassDeriver().derive(GrammarNodes.model(
                GrammarNodes.rule("assignment", GrammarNodes.seq(
                        GrammarNodes.label("target", GrammarNodes.ref("identifier")),
                        GrammarNodes.label("value", GrammarNodes.ref("expression")))),
                GrammarNodes.rule("identifier", GrammarNodes.ref("nameToken")),
                GrammarNodes.rule("expression", GrammarNodes.choice(
                        GrammarNodes.ref("functionCall"),
                        GrammarNodes.ref("binaryExpression"))),
                GrammarNodes.rule("functionCall", GrammarNodes.ref("identifier")),
                GrammarNodes.rule("binaryExpression", GrammarNodes.ref("identifier")),
                GrammarNodes.rule("nameToken", GrammarNodes.lit("ID"))
        ));

        String rendered = new AstXirWriter().write(astModel);

        assertTrue(rendered.startsWith("(?xdm)\n"));
        assertTrue(rendered.contains("(class Assignment)"));
        assertTrue(rendered.contains("(rel Assignment target Identifier 1)"));
        assertTrue(rendered.contains("(isa BinaryExpression Expression)"));
        assertFalse(rendered.contains("(."));
    }

    @Test
    void writesEmptySequenceAndRejectsNullModel() {
        AstXirWriter writer = new AstXirWriter();
        assertEquals("(?xdm)\n", writer.write(new AstModel(Set.of(), List.of(), List.of())));
        assertThrows(NullPointerException.class, () -> writer.write(null));
    }

    @Test
    void escapesValuesWithoutInventingJavaStyleEscapes() {
        AstModel model = new AstModel(
                Set.of(new AstClass(""), new AstClass("A B"), new AstClass("path\\name"),
                        new AstClass("quote\"name"), new AstClass("line\nbreak"),
                        new AstClass("name=value"), new AstClass("close)"),
                        new AstClass("1=2"), new AstClass("https://x/?a=b"),
                        new AstClass("ns:name=value"), new AstClass("a\u0301=value")),
                List.of(new AstRelation("A B", "role space", "path\\name",
                        Cardinality.OPTIONAL, RelationKind.REF)),
                List.of(new AstInheritance("quote\"name", "line\nbreak")));

        assertEquals("""
                (?xdm)
                (class "")
                (class 1=2)
                (class "A B")
                (class "a\u0301=value")
                (class "close)")
                (class https://x/?a=b)
                (class "line
                break")
                (class "name=value")
                (class "ns:name=value")
                (class "path\\\\name")
                (class "quote\\"name")
                (ref "A B" "role space" "path\\\\name" ?)
                (isa "quote\\"name" "line
                break")
                """, new AstXirWriter().write(model));
    }

    @Test
    void ordersClassesRelationsAndInheritanceDeterministically() {
        AstModel model = new AstModel(
                Set.of(new AstClass("Z"), new AstClass("A")),
                List.of(
                        new AstRelation("Z", "last", "A", Cardinality.PLUS, RelationKind.REL),
                        new AstRelation("A", "first", "Z", Cardinality.STAR, RelationKind.REL)),
                List.of(new AstInheritance("Z", "A"), new AstInheritance("A", "Z")));

        assertEquals("""
                (?xdm)
                (class A)
                (class Z)
                (rel A first Z *)
                (rel Z last A +)
                (isa A Z)
                (isa Z A)
                """, new AstXirWriter().write(model));
    }

    @Test
    void ordersRelationsWithMatchingNamesRegardlessOfInputOrder() {
        AstRelation one = new AstRelation("A", "role", "B", Cardinality.ONE, RelationKind.REL);
        AstRelation many = new AstRelation("A", "role", "B", Cardinality.STAR, RelationKind.REL);
        AstRelation ref = new AstRelation("A", "role", "B", Cardinality.ONE, RelationKind.REF);
        AstModel first = new AstModel(Set.of(), List.of(one, many, ref), List.of());
        AstModel second = new AstModel(Set.of(), List.of(ref, many, one), List.of());
        assertEquals("""
                (?xdm)
                (ref A role B 1)
                (rel A role B *)
                (rel A role B 1)
                """, new AstXirWriter().write(first));
        assertEquals(new AstXirWriter().write(first), new AstXirWriter().write(second));
    }

    @Test
    void quotesOnlyAmbiguousAssociationLikeText() {
        String[][] cases = {
                {"=value", "=value"},
                {":a=value", ":a=value"},
                {"a:=value", "a:=value"},
                {"a:b:c=value", "a:b:c=value"},
                {"a@b=value", "a@b=value"},
                {"_name=value", "\"_name=value\""},
                {"a_b=value", "\"a_b=value\""},
                {"a-b=value", "\"a-b=value\""},
                {"a.b=value", "\"a.b=value\""},
                {"a\u00b7b=value", "\"a\u00b7b=value\""},
                {"a\u203fb=value", "\"a\u203fb=value\""},
                {"a\u2040b=value", "\"a\u2040b=value\""},
                {"a\u093e=value", "\"a\u093e=value\""},
                {"a\u20dd=value", "\"a\u20dd=value\""},
                {"\uD83D\uDCA1=value", "\"\uD83D\uDCA1=value\""},
                {"\u200da=value", "\"\u200da=value\""},
                {"a\u00a0b", "\"a\u00a0b\""}
        };
        for (String[] example : cases) {
            AstModel model = new AstModel(Set.of(new AstClass(example[0])), List.of(), List.of());
            assertEquals("(?xdm)\n(class " + example[1] + ")\n", new AstXirWriter().write(model));
        }
    }
}
