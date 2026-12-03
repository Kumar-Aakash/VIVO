/* $This file is distributed under the terms of the license in LICENSE$ */

package edu.cornell.mannlib.vitro.webapp.visualization.personpubcount;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.StringReader;

import org.apache.commons.logging.LogFactory;
import org.apache.jena.query.QueryExecution;
import org.apache.jena.query.QueryExecutionFactory;
import org.apache.jena.query.QueryFactory;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.rdf.model.Property;
import org.apache.jena.rdf.model.Resource;
import org.junit.Test;

/**
 * The person publication sparkline is built from {@link PersonPublicationCountQueryRunner}'s
 * construct query. Publications hidden on the profile are authorships with
 * core:hideFromDisplay "true", and that query has to leave them out.
 */
public class PersonPublicationCountQueryRunnerTest {

    private static final String PERSON = "http://example.org/alice";
    private static final String CORE = "http://vivoweb.org/ontology/core#";
    private static final String FOAF = "http://xmlns.com/foaf/0.1/";
    private static final String BIBO = "http://purl.org/ontology/bibo/";
    private static final String VITRO = "http://vitro.mannlib.cornell.edu/ns/vitro/0.7#";

    @Test
    public void sparklineConstructOmitsAuthorshipsHiddenFromTheProfile() {
        Model source = model(
                "http://example.org/visible", null,
                "http://example.org/hidden-string", "true",
                "http://example.org/hidden-boolean", Boolean.TRUE,
                "http://example.org/shown-false", "false");

        Model constructed = construct(source);

        assertTrue(links(constructed, "http://example.org/visible"));
        assertTrue("a hideFromDisplay value other than true stays in the sparkline",
                links(constructed, "http://example.org/shown-false"));
        assertFalse("plain literal \"true\" is what Manage publications writes",
                links(constructed, "http://example.org/hidden-string"));
        assertFalse("boolean true is the same flag",
                links(constructed, "http://example.org/hidden-boolean"));
    }

    private static boolean links(Model constructed, String documentUri) {
        Property authorOf = constructed.createProperty(CORE + "authorOf");
        Resource person = constructed.createResource(PERSON);
        Resource document = constructed.createResource(documentUri);
        return constructed.contains(person, authorOf, document);
    }

    private static Model construct(Model source) {
        PersonPublicationCountQueryRunner runner = new PersonPublicationCountQueryRunner(
                PERSON, null, LogFactory.getLog(PersonPublicationCountQueryRunnerTest.class));
        Model constructed = ModelFactory.createDefaultModel();
        QueryExecution execution = QueryExecutionFactory.create(
                QueryFactory.create(runner.getSparqlConstruct(PERSON)), source);
        try {
            execution.execConstruct(constructed);
        } finally {
            execution.close();
        }
        return constructed;
    }

    /**
     * @param hidden null when the authorship is not hidden, otherwise the
     *        hideFromDisplay literal ("true", "false", or boolean true)
     */
    private static Model model(Object... documentAndHiddenFlag) {
        StringBuilder turtle = new StringBuilder();
        turtle.append("@prefix core: <").append(CORE).append("> .\n");
        turtle.append("@prefix foaf: <").append(FOAF).append("> .\n");
        turtle.append("@prefix bibo: <").append(BIBO).append("> .\n");
        turtle.append("@prefix vitro: <").append(VITRO).append("> .\n");
        turtle.append("@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n");
        turtle.append("@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .\n");
        turtle.append("<").append(PERSON).append("> a foaf:Person ;\n");
        turtle.append("    rdfs:label \"Alice\" .\n");

        for (int i = 0; i < documentAndHiddenFlag.length; i += 2) {
            String document = (String) documentAndHiddenFlag[i];
            Object hidden = documentAndHiddenFlag[i + 1];
            String authorship = document + "-authorship";
            String dateValue = document + "-date";
            turtle.append("<").append(PERSON).append("> core:relatedBy <").append(authorship).append("> .\n");
            turtle.append("<").append(authorship).append("> a core:Authorship ;\n");
            turtle.append("    core:relates <").append(document).append("> .\n");
            if (hidden instanceof Boolean) {
                turtle.append("<").append(authorship).append("> core:hideFromDisplay ")
                        .append(hidden).append(" .\n");
            } else if (hidden instanceof String) {
                turtle.append("<").append(authorship).append("> core:hideFromDisplay \"")
                        .append(hidden).append("\" .\n");
            }
            turtle.append("<").append(document).append("> a bibo:Document ;\n");
            turtle.append("    rdfs:label \"Title\" ;\n");
            turtle.append("    vitro:mostSpecificType bibo:AcademicArticle ;\n");
            turtle.append("    core:dateTimeValue <").append(dateValue).append("> .\n");
            turtle.append("<").append(dateValue).append("> core:dateTime ")
                    .append("\"2019-06-01T00:00:00\"^^xsd:dateTime .\n");
        }

        Model model = ModelFactory.createDefaultModel();
        model.read(new StringReader(turtle.toString()), null, "TTL");
        return model;
    }
}
