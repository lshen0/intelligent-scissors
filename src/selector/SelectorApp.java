package selector;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import scissors.ScissorsSelectionModel;
import selector.SelectionModel.SelectionState;

/**
 * A graphical application for selecting and extracting regions of images.
 */
public class SelectorApp implements PropertyChangeListener {

    /**
     * Our application window.  Disposed when application exits.
     */
    private final JFrame frame;

    /**
     * Component for displaying the current image and selection tool.
     */
    private final ImagePanel imgPanel;

    /**
     * The current state of the selection tool.  Must always match the model used by `imgPanel`.
     */
    private SelectionModel model;

    /* Components whose state must be changed during the selection process. */
    private JMenuItem saveItem;
    private JMenuItem undoItem;
    private JButton cancelButton;
    private JButton undoButton;
    private JButton resetButton;
    private JButton finishButton;
    private final JLabel statusLabel;

    // New in A6
    /**
     * Progress bar to indicate the progress of a model that needs to do long calculations in a
     * "processing" state.
     */
    private JProgressBar processingProgress;

    /**
     * Construct a new application instance.  Initializes GUI components, so must be invoked on the
     * Swing Event Dispatch Thread.  Does not show the application window (call `start()` to do
     * that).
     */
    public SelectorApp() {
        // Initialize application window
        frame = new JFrame("Selector");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        // Add status bar
        statusLabel = new JLabel();
        frame.add(statusLabel, BorderLayout.SOUTH);

        // Add image component with scrollbars
        imgPanel = new ImagePanel();
        JScrollPane scrollPane = new JScrollPane(imgPanel);
        scrollPane.setPreferredSize(new Dimension(600, 600));
        frame.add(scrollPane, BorderLayout.CENTER);

        // Add menu bar
        frame.setJMenuBar(makeMenuBar());

        // Add control buttons
        frame.add(makeControlPanel(), BorderLayout.EAST);

        // Controller: Set initial selection tool and update components to reflect its state
        setSelectionModel(new PointToPointSelectionModel(true));

        // New in A6: Add progress bar
        processingProgress = new JProgressBar();
        frame.add(processingProgress, BorderLayout.PAGE_START);
    }

    /**
     * Create and populate a menu bar with our application's menus and items and attach listeners.
     * Should only be called from constructor, as it initializes menu item fields.
     */
    private JMenuBar makeMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        // Create and populate File menu
        JMenu fileMenu = new JMenu("File");
        menuBar.add(fileMenu);
        JMenuItem openItem = new JMenuItem("Open...");
        fileMenu.add(openItem);
        saveItem = new JMenuItem("Save...");
        fileMenu.add(saveItem);
        JMenuItem closeItem = new JMenuItem("Close");
        fileMenu.add(closeItem);
        JMenuItem exitItem = new JMenuItem("Exit");
        fileMenu.add(exitItem);

        // Create and populate Edit menuow t
        JMenu editMenu = new JMenu("Edit");
        menuBar.add(editMenu);
        undoItem = new JMenuItem("Undo");
        editMenu.add(undoItem);

        // Controller: Attach menu item listeners
        openItem.addActionListener(e -> openImage());
        closeItem.addActionListener(e -> imgPanel.setImage(null));
        saveItem.addActionListener(e -> saveSelection());
        exitItem.addActionListener(e -> frame.dispose());
        undoItem.addActionListener(e -> model.undo());

        return menuBar;
    }

    /**
     * Return a panel containing buttons for controlling image selection.  Should only be called
     * from constructor, as it initializes button fields.
     */
    private JPanel makeControlPanel() {
        // Create and populate control panel
        JPanel controlPanel = new JPanel(new GridLayout(5, 1));

        cancelButton = new JButton("Cancel");
        controlPanel.add(cancelButton);
        undoButton = new JButton("Undo");
        controlPanel.add(undoButton);
        resetButton = new JButton("Reset");
        controlPanel.add(resetButton);
        finishButton = new JButton("Finish");
        controlPanel.add(finishButton);

        // Controller: Attach menu item listeners
        cancelButton.addActionListener(e -> model.cancelProcessing());
        undoButton.addActionListener(e -> model.undo());
        resetButton.addActionListener(e -> model.reset());
        finishButton.addActionListener(e -> model.finishSelection());

        String[] models = new String[]{"Point-to-point", "Spline", "Intelligent scissors: gray",
                                                                    "Intelligent scissors: RGB"};
        JComboBox<String> cb = new JComboBox<>(models);
        cb.setEditable(false);

        cb.addActionListener(e -> {
            String modelName = (String) cb.getSelectedItem();

            if (modelName.equals("Point-to-point")) {
                setSelectionModel(new PointToPointSelectionModel(model));
            } else if (modelName.equals("Spline")) {
                setSelectionModel(new SplineSelectionModel(model));
            } else if (modelName.equals("Intelligent scissors: gray")) {
                setSelectionModel(new ScissorsSelectionModel("CrossGradMono", model));
            } else if (modelName.equals("Intelligent scissors: RGB")) {
                setSelectionModel(new ScissorsSelectionModel("CrossGradMulti", model));

            } else {
                setSelectionModel(model);
            }
        });

        // Add the combo box to the control panel
        controlPanel.add(cb);

        return controlPanel;
    }

    /**
     * Start the application by showing its window.
     */
    public void start() {
        // Compute ideal window size
        frame.pack();

        frame.setVisible(true);
    }

    /**
     * React to property changes in an observed model.  Supported properties include: * "state":
     * Update components to reflect the new selection state; "property": Update the processing
     * progress bar.
     */
    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if ("state".equals(evt.getPropertyName())) {
            reflectSelectionState(model.state());
        }

        //  When the model transitions into a state that is "processing", set the progress bar to
        //  "indeterminate" mode.  That way, the user sees that something is happening even before
        //  the model has an estimate of its progress.
        if(model.state().isProcessing()) {
            processingProgress.setIndeterminate(true);
        }

        //  When the model transitions to any other state, ensure that the progress bar's value is
        //  0 and that it is not in "indeterminate" mode.  The progress bar should look inert if
        //  the model isn't currently processing.
        else {
            processingProgress.setIndeterminate(false);
            processingProgress.setValue(0);
        }

        // Upon receiving a "progress" property change, set the progress bar's value to the new
        // progress value (which will be an integer in [0..100]) and ensure it is not in
        //  "indeterminate" mode.  You need to use the event object to get the new value.
        if ("progress".equals(evt.getPropertyName())) {
            processingProgress.setIndeterminate(false);
            processingProgress.setValue((int)evt.getNewValue());
        }
    }

    /**
     * Update components to reflect a selection state of `state`.  Disable buttons and menu items
     * whose actions are invalid in that state, and update the status bar.
     */
    private void reflectSelectionState(SelectionState state) {
        // Update status bar to show current state
        statusLabel.setText(state.toString());

        cancelButton.setEnabled(state.isProcessing());
        resetButton.setEnabled(!state.isEmpty());
        undoButton.setEnabled(state.canUndo());
        finishButton.setEnabled(state.canFinish());

        saveItem.setEnabled(state.isFinished());
        undoItem.setEnabled(state.canUndo());

        // Update status bar
        statusLabel.setText(state.toString());
    }

    /**
     * Return the model of the selection tool currently in use.
     */
    public SelectionModel getSelectionModel() {
        return model;
    }

    /**
     * Use `newModel` as the selection tool and update our view to reflect its state.  This
     * application will no longer respond to changes made to its previous selection model and will
     * instead respond to property changes from `newModel`.
     */
    public void setSelectionModel(SelectionModel newModel) {
        // Stop listening to old model
        if (model != null) {
            model.removePropertyChangeListener(this);
        }

        imgPanel.setSelectionModel(newModel);
        model = imgPanel.selection();
        model.addPropertyChangeListener("state", this);
        // New in A6: Listen for "progress" events
        model.addPropertyChangeListener("progress", this);

        // Since the new model's initial state may be different from the old model's state, manually
        //  trigger an update to our state-dependent view.
        reflectSelectionState(model.state());
    }

    /**
     * Start displaying and selecting from `img` instead of any previous image.  Argument may be
     * null, in which case no image is displayed and the current selection is reset.
     */
    public void setImage(BufferedImage img) {
        imgPanel.setImage(img);
    }

    /**
     * Allow the user to choose a new image from an "open" dialog.  If they do, start displaying and
     * selecting from that image.  Show an error message dialog (and retain any previous image) if
     * the chosen image could not be opened.
     */
    private void openImage() {
        JFileChooser chooser = new JFileChooser();
        // Start browsing in current directory
        chooser.setCurrentDirectory(new File(System.getProperty("user.dir")));
        // Filter for file extensions supported by Java's ImageIO readers
        chooser.setFileFilter(new FileNameExtensionFilter("Image files",
                ImageIO.getReaderFileSuffixes()));

        // Show an "open file" dialog using the above chooser [1].
        int returnVal = chooser.showOpenDialog(frame);

        // If the user selects a file, read it into a BufferedImage [2], then set that as the
        // current image (by calling `this.setImage()`).
        BufferedImage img = null;

        if (returnVal == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();

            // If a problem occurs when reading the file (either an exception is thrown or null is
            // returned), show an error dialog with a descriptive title and message [3].
            try {
                img = ImageIO.read(file);

                if (img != null) {
                    this.setImage(img);
                } else {
                    JOptionPane.showMessageDialog(frame, "Could not read file.",
                            "Error occurred", JOptionPane.ERROR_MESSAGE);
                }
            } catch (IOException e) {
                JOptionPane.showMessageDialog(frame, "Could not read image.",
                        "Error occurred", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /**
     * Save the selected region of the current image to a file selected from a "save" dialog. Show
     * an error message dialog if the image could not be saved.
     */
    private void saveSelection() {
        JFileChooser chooser = new JFileChooser();
        // Start browsing in current directory
        chooser.setCurrentDirectory(new File(System.getProperty("user.dir")));
        // We always save in PNG format, so only show existing PNG files
        chooser.setFileFilter(new FileNameExtensionFilter("PNG images", "png"));

        // Show a "save file" dialog using the above chooser [1].
        int returnVal = chooser.showSaveDialog(frame);

        // If the user selects a file, write an image containing the selected pixels to the file [2]
        if (returnVal == JFileChooser.APPROVE_OPTION) {

            // If a problem occurs when opening or writing to the file, show an error dialog with
            // the class of the exception as its title and the exception's message as its text [2].
            try {
                File file = chooser.getSelectedFile();
                model.saveSelection(new FileOutputStream(file));

            } catch (IOException e) {
                JOptionPane.showMessageDialog(frame, e.getMessage(), "IOException",
                        JOptionPane.ERROR_MESSAGE);
                saveSelection();
            }
        }
    }

    /**
     * Run an instance of SelectorApp.  No program arguments are expected.
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            // Set Swing theme to look the same (and less old) on all operating systems.
            try {
                UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
            } catch (Exception ignored) {
                /* If the Nimbus theme isn't available, just use the platform default. */
            }

            // Create and start the app
            SelectorApp app = new SelectorApp();
            app.start();
        });
    }
}
