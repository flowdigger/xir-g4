package org.flowdigger.ast.core;

import org.flowdigger.ast.core.model.AstClass;
import org.flowdigger.ast.core.model.AstInheritance;
import org.flowdigger.ast.core.model.AstModel;
import org.flowdigger.ast.core.model.AstRelation;
import org.flowdigger.ast.core.model.RelationKind;
import org.flowdigger.xir.Xir1Emitter;
import org.flowdigger.xir.XirName;
import org.flowdigger.xir.XirProfile;
import org.flowdigger.xir.XirReceiver;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.util.Comparator;
import java.util.Objects;

/**
 * Renders AST classes and relationships as an XIR 1 XDM sequence.
 */
public final class AstXirWriter {
    public String write(final AstModel astModel) {
        StringWriter out = new StringWriter();
        try {
            write(astModel, out);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to render AST XIR", e);
        }
        return out.toString();
    }

    /**
     * Writes an AST model without closing the supplied writer.
     * @throws IOException if the output fails
     */
    public void write(final AstModel astModel, final Writer writer) throws IOException {
        Objects.requireNonNull(astModel, "astModel");
        Objects.requireNonNull(writer, "writer");
        XirReceiver out = new Xir1Emitter(writer, XirProfile.XDM);
        out.startSequence();

        for (AstClass astClass : astModel.classes().stream()
                .sorted(Comparator.comparing(AstClass::name)).toList()) {
            emit(out, "class", "name", astClass.name());
        }
        for (AstRelation rel : astModel.relations().stream()
                .sorted(Comparator
                        .comparing(AstRelation::sourceClass)
                        .thenComparing(AstRelation::roleName)
                        .thenComparing(AstRelation::targetClass)
                        .thenComparing(AstXirWriter::relationName)
                        .thenComparing(relation -> relation.cardinality().symbol())).toList()) {
            emit(out, relationName(rel),
                    "source", rel.sourceClass(), "role", rel.roleName(),
                    "target", rel.targetClass(), "cardinality", rel.cardinality().symbol());
        }
        for (AstInheritance isa : astModel.inheritances().stream()
                .sorted(Comparator.comparing(AstInheritance::childClass)
                        .thenComparing(AstInheritance::parentClass)).toList()) {
            emit(out, "isa", "child", isa.childClass(), "parent", isa.parentClass());
        }

        out.endSequence();
        writer.write('\n');
    }

    private static void emit(final XirReceiver out, final String nodeName, final String... attributes)
            throws IOException {
        out.startElement(name(nodeName));
        for (int i = 0; i < attributes.length; i += 2) {
            out.attribute(name(attributes[i]), Objects.requireNonNull(attributes[i + 1], "AST value"));
        }
        out.endElement();
    }

    private static XirName name(final String localName) {
        return new XirName("", localName, "");
    }

    private static String relationName(final AstRelation relation) {
        return Objects.requireNonNull(relation.kind(), "relation kind") == RelationKind.REF ? "ref" : "rel";
    }
}
