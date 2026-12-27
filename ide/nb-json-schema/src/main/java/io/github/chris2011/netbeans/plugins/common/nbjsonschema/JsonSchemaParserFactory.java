package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import java.util.Collection;
import org.netbeans.modules.parsing.api.Snapshot;
import org.netbeans.modules.parsing.spi.ParserFactory;

/**
 * DEAKTIVIERT - Parser verursacht Konflikte mit NetBeans' internem JavaScript/JSON Parser.
 *
 * Die Schema-Validierung würde den internen Parser überschreiben und Probleme verursachen.
 * Wir nutzen stattdessen nur CompletionProvider für Code-Completion.
 *
 * Für zukünftige Schema-Validierung sollte ein ErrorHintsProvider verwendet werden,
 * der mit dem bestehenden Parser zusammenarbeitet statt ihn zu ersetzen.
 */
// @MimeRegistrations({
//     @MimeRegistration(mimeType = "application/json", service = JsonSchemaParserFactory.class),
//     @MimeRegistration(mimeType = "application/schema+json", service = JsonSchemaParserFactory.class),
//     @MimeRegistration(mimeType = "text/x-json", service = JsonSchemaParserFactory.class),
//     @MimeRegistration(mimeType = "text/package+x-json", service = JsonSchemaParserFactory.class)
// })
public class JsonSchemaParserFactory extends ParserFactory {

    @Override
    public org.netbeans.modules.parsing.spi.Parser createParser(Collection<Snapshot> clctn) {
        return new JsonSchemaParser();
    }
}
