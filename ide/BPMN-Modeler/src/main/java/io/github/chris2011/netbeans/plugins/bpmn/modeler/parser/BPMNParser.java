package io.github.chris2011.netbeans.plugins.bpmn.modeler.parser;

import java.awt.Point;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Parser for BPMN 2.0 XML files
 */
public class BPMNParser {

    private Document document;
    private Map<String, BPMNElement> elements = new HashMap<>();
    private Map<String, BPMNShape> shapes = new HashMap<>();

    public void parse(InputStream inputStream) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        DocumentBuilder builder = factory.newDocumentBuilder();
        document = builder.parse(inputStream);

        parseElements();
        parseShapes();
    }

    private void parseElements() {
        // Parse start events
        NodeList startEvents = document.getElementsByTagName("startEvent");
        for (int i = 0; i < startEvents.getLength(); i++) {
            Element element = (Element) startEvents.item(i);
            String id = element.getAttribute("id");
            String name = element.getAttribute("name");
            elements.put(id, new BPMNElement(id, name, "startEvent"));
        }

        // Parse end events
        NodeList endEvents = document.getElementsByTagName("endEvent");
        for (int i = 0; i < endEvents.getLength(); i++) {
            Element element = (Element) endEvents.item(i);
            String id = element.getAttribute("id");
            String name = element.getAttribute("name");
            elements.put(id, new BPMNElement(id, name, "endEvent"));
        }

        // Parse tasks
        NodeList tasks = document.getElementsByTagName("task");
        for (int i = 0; i < tasks.getLength(); i++) {
            Element element = (Element) tasks.item(i);
            String id = element.getAttribute("id");
            String name = element.getAttribute("name");
            elements.put(id, new BPMNElement(id, name, "task"));
        }

        // Parse gateways
        String[] gatewayTypes = {"exclusiveGateway", "parallelGateway", "inclusiveGateway"};
        for (String gatewayType : gatewayTypes) {
            NodeList gateways = document.getElementsByTagName(gatewayType);
            for (int i = 0; i < gateways.getLength(); i++) {
                Element element = (Element) gateways.item(i);
                String id = element.getAttribute("id");
                String name = element.getAttribute("name");
                elements.put(id, new BPMNElement(id, name, gatewayType));
            }
        }
    }

    private void parseShapes() {
        // Parse BPMNShape elements from BPMNDiagram/BPMNPlane
        NodeList shapeNodes = document.getElementsByTagNameNS("*", "BPMNShape");
        for (int i = 0; i < shapeNodes.getLength(); i++) {
            Element shapeElement = (Element) shapeNodes.item(i);
            String bpmnElement = shapeElement.getAttribute("bpmnElement");

            // Get Bounds
            NodeList boundsNodes = shapeElement.getElementsByTagNameNS("*", "Bounds");
            if (boundsNodes.getLength() > 0) {
                Element boundsElement = (Element) boundsNodes.item(0);
                double x = Double.parseDouble(boundsElement.getAttribute("x"));
                double y = Double.parseDouble(boundsElement.getAttribute("y"));
                double width = Double.parseDouble(boundsElement.getAttribute("width"));
                double height = Double.parseDouble(boundsElement.getAttribute("height"));

                shapes.put(bpmnElement, new BPMNShape(bpmnElement,
                    new Point((int)x, (int)y), (int)width, (int)height));
            }
        }
    }

    public Map<String, BPMNElement> getElements() {
        return elements;
    }

    public Map<String, BPMNShape> getShapes() {
        return shapes;
    }

    /**
     * BPMN Element (process element)
     */
    public static class BPMNElement {
        private String id;
        private String name;
        private String type;

        public BPMNElement(String id, String name, String type) {
            this.id = id;
            this.name = name;
            this.type = type;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public String getType() { return type; }
    }

    /**
     * BPMN Shape (diagram interchange)
     */
    public static class BPMNShape {
        private String elementId;
        private Point position;
        private int width;
        private int height;

        public BPMNShape(String elementId, Point position, int width, int height) {
            this.elementId = elementId;
            this.position = position;
            this.width = width;
            this.height = height;
        }

        public String getElementId() { return elementId; }
        public Point getPosition() { return position; }
        public int getWidth() { return width; }
        public int getHeight() { return height; }
    }
}
