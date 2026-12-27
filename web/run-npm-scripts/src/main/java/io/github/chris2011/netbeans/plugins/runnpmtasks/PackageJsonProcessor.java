package io.github.chris2011.netbeans.plugins.runnpmtasks;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.text.Document;
import javax.swing.text.StyledDocument;
import io.github.chris2011.netbeans.plugins.runnpmtasks.task.ITaskProcessor;
import io.github.chris2011.netbeans.plugins.runnpmtasks.task.Task;
import org.json.JSONException;
import org.json.JSONObject;
import org.netbeans.api.project.FileOwnerQuery;
import org.netbeans.api.project.Project;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.text.NbDocument;
import org.openide.util.Exceptions;

/**
 *
 * @author clenz
 */
public class PackageJsonProcessor implements ITaskProcessor {

    public final List<Task> currentTasks;
    private StyledDocument document;

    public PackageJsonProcessor(StyledDocument document) {
        this.currentTasks = new ArrayList<>();
        this.document = document;
    }

    @Override
    public List<Task> getTasks() {
        return currentTasks;
    }

    @Override
    public void updateTasksList(String text) {
        currentTasks.clear();

        try {
            // Überprüfe, ob der JSON-Text möglicherweise gültig ist
            if (isValidJSON(text)) {
                JSONObject jsonObject = new JSONObject(text);
                JSONObject scriptsObject = jsonObject.optJSONObject("scripts");

                if (scriptsObject != null) {
                    Set<String> keySet = scriptsObject.keySet();
                    int scriptsStart = text.indexOf("\"scripts\":");

                    if (scriptsStart != -1) {
                        int scriptsEnd = findClosingBracket(text, scriptsStart + "\"scripts\":".length());
                        if (scriptsEnd != -1) {
                            String scriptsContent = text.substring(scriptsStart, scriptsEnd);
                            for (String key : keySet) {
                                String taskName = key;
                                Pattern pattern = Pattern.compile("\"" + Pattern.quote(taskName) + "\"\\s*:");
                                Matcher matcher = pattern.matcher(scriptsContent);

                                while (matcher.find()) {
                                    currentTasks.add(new Task(taskName, NbDocument.findLineNumber(document, scriptsStart + matcher.start())));
                                }
                            }
                        }
                    }
                }
            } else {
                System.out.println("Unvollständiges oder ungültiges JSON, überspringe Verarbeitung");
            }
        } catch (Exception e) {
            // JSON Parsing Fehler abfangen und behandeln
            System.out.println("Fehler beim JSON Parsing: " + e.getMessage());
        }
    }

    @Override
    public void runTask(String task) {
        NpmExecutable npmExecutable = NpmExecutable.getDefaultNpm(getProjectByDocument(document));
        ArrayList<String> runArguments = new ArrayList<>();
        runArguments.add("run");
        runArguments.add(task);

        Future<Integer> taskFuture = npmExecutable.generate(runArguments);
        executeTask(taskFuture);
    }

    private void attachNetBeansDebuggerToNodeJs(int debugPort) {
//        try {
        // Hole das Debugger-Manager-Objekt von NetBeans
//            javascript-debuggerinfo
//            nodejs-debugger
//                    "javascript/nodejs-debugger", // Benutze die Node.js-Debugger-Kennung von NetBeans
//javascript-cdtsession
//javascript-cdtdebuginfo
//            CDTDebugger dbg = new CDTDebugger(endpoint, properties, finishCallback);
//            DebuggerEngine[] engines = DebuggerManager.getDebuggerManager().startDebugging(
//                DebuggerInfo.create(
//                    "javascript-cdtdebuginfo", // Benutze die Node.js-Debugger-Kennung von NetBeans
//                    new Object[]{
//                        "localhost:" + debugPort // Verbindet den Debugger mit dem angegebenen Debug-Port
//                    }
//                )
//            );

//            if (engines.length == 0) {
//                JOptionPane.showMessageDialog(null, "Unable to attach the NetBeans debugger to the Node.js process.");
//                System.out.println("Unable to attach the NetBeans debugger to the Node.js process.");
//            } else {
//                JOptionPane.showMessageDialog(null, "NetBeans debugger successfully attached to Node.js process on port " + debugPort);
//                System.out.println("NetBeans debugger successfully attached to Node.js process on port " + debugPort);
//            }
//        } catch (Exception e) {
//            e.printStackTrace();
//            JOptionPane.showMessageDialog(null, "Failed to attach debugger: " + e.getMessage());
//            System.out.println("Failed to attach debugger: " + e.getMessage());
//        }
    }

    @Override
    public void debugTask(String task) {
        try {
            // NpmExecutable zum Starten des Node.js-Prozesses im Debug-Modus
            NpmExecutable npmExecutable = NpmExecutable.getDefaultNode(getProjectByDocument(document)); // Hier wird der Node.js Pfad verwendet
            ArrayList<String> runArguments = new ArrayList<>();
            runArguments.add("--inspect-brk=65524");  // Manuelles Starten des Debuggers auf Port 65524
            runArguments.add(NpmExecutable.NPM_NAME);  // Node.js-Befehl
            runArguments.add("run");
            runArguments.add(task);  // NPM Task wie "serve", "prepack" etc.

            // Starte den Node.js-Prozess mit Debug-Argumenten
            Future<Integer> taskFuture = npmExecutable.generate(runArguments);

            // Warte kurz, damit Node.js Zeit hat, im Debug-Modus zu starten
            new Thread(() -> {
                try {
                    Thread.sleep(2000); // Kurze Verzögerung, um sicherzustellen, dass der Prozess gestartet wurde

                    // Manuelles Starten des NetBeans-Debuggers und Verbinden mit dem Port 65524
                    attachNetBeansDebuggerToNodeJs(65524); // NetBeans mit dem Debug-Port verbinden

                    // Warte auf den Abschluss des Node.js-Tasks
                    executeTask(taskFuture);

                } catch (InterruptedException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }).start();

        } catch (Exception ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    private boolean isValidJSON(String text) {
        try {
            new JSONObject(text);  // Versuche, den Text als JSONObject zu parsen
            return true;  // Wenn kein Fehler auftritt, ist es ein gültiges JSON
        } catch (JSONException e) {
            return false;  // Wenn ein Fehler auftritt, ist es ungültig oder unvollständig
        }
    }

    private void executeTask(Future<Integer> taskFuture) {
        try {
            taskFuture.get(1, TimeUnit.MINUTES);
        } catch (InterruptedException | ExecutionException | TimeoutException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    private int findClosingBracket(String text, int startIndex) {
        int openBrackets = 1;
        for (int i = startIndex; i < text.length(); i++) {
            if (text.charAt(i) == '{') {
                openBrackets++;
            } else if (text.charAt(i) == '}') {
                openBrackets--;
                if (openBrackets == 0) {
                    return i + 1;
                }
            }
        }
        return -1;
    }

    private Project getProjectByDocument(StyledDocument document) {
        return FileOwnerQuery.getOwner(getFileObjectByDocument(document));
    }

    private FileObject getFileObjectByDocument(StyledDocument document) {
        Object streamDescription = document.getProperty(Document.StreamDescriptionProperty);

        if (streamDescription instanceof DataObject) {
            DataObject dataObject = (DataObject) streamDescription;

            return dataObject.getPrimaryFile();
        }

        return null;
    }
}
