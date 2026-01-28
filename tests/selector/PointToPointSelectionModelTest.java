package selector;

import static org.junit.jupiter.api.Assertions.*;
import static selector.PointToPointSelectionModel.PointToPointState.*;

import java.awt.Point;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedList;
import java.util.List;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import selector.SelectionModel.SelectionState;

/**
 * A test suite for `PointToPointSelectionModel`, which also covers inherited methods defined in
 * `SelectionModel`.
 */
class PointToPointSelectionModelTest {

    // Note: All selection models are constructed with `notifyOnEdt=false` so that property change
    //  listeners will be notified immediately on the test thread, rather than asynchronously on
    //  Swing's EDT.

    @DisplayName("WHEN a new model is constructed without providing a previous selection, THEN it "
            + "will be in the NO_SELECTION state, AND its selection will be empty")
    @Test
    void testDefaultConstruction() {
        SelectionModel model = new PointToPointSelectionModel(false);
        assertEquals(NO_SELECTION, model.state());
        assertTrue(model.selection().isEmpty());
    }


    @DisplayName(
            "[Task 2A] GIVEN a model in the NO_SELECTION state, WHEN a point is added, THEN the model "
                    + "will transition to the SELECTING state, notifying listeners that its 'state' "
                    + "property has changed, AND the selection will still be empty, AND the model's last "
                    + "point will be the provided point.")
    @Test
    void testStart() {
        // Set up the test scenario and start listening for events
        SelectionModel model = new PointToPointSelectionModel(false);
        PclTester observer = new PclTester();
        model.addPropertyChangeListener(observer);

        // Perform the test action
        Point newPoint = new Point(0, 0);
        model.addPoint(newPoint);

        // Verify the consequences
        // Note: A point-to-point model should never enter PROCESSING, so no need to wait
        observer.assertChangedTo("state", SELECTING);
        assertEquals(SELECTING, model.state());

        observer.assertNotChanged("selection");
        assertTrue(model.selection().isEmpty());

        assertEquals(newPoint, model.lastPoint());
    }


    @DisplayName(
            "[Task 2B] GIVEN a model whose start point has been chosen but whose selection is currently "
                    + "empty, WHEN a live wire is requested to a location, THEN it will return a straight "
                    + "line segment from its start to the location.")
    @Test
    void testLiveWireStarting() {
        // Set up the test scenario
        SelectionModel model = new PointToPointSelectionModel(false);
        Point startPoint = new Point(0, 0);
        model.addPoint(startPoint);

        // Perform the test action
        Point mouseLocation = new Point(1, 2);
        PolyLine wire = model.liveWire(mouseLocation);

        // Verify the consequences
        PolyLine expectedWire = new PolyLine(startPoint, mouseLocation);
        assertEquals(expectedWire, wire);
    }

    @DisplayName(
            "[Task 2E] GIVEN a model whose start point has been chosen but whose selection is currently "
                    + "empty, WHEN an undo is requested, THEN it will transition to the NO_SELECTION "
                    + "state AND its selection will still be empty.")
    @Test
    void testUndoStarting() {
        // Set up the test scenario
        SelectionModel model = new PointToPointSelectionModel(false);
        model.addPoint(new Point(0, 0));

        // Only listen for events after we are done with test setup
        PclTester observer = new PclTester();
        model.addPropertyChangeListener(observer);

        // Perform the test action
        model.undo();

        // Verify the consequences
        observer.assertChangedTo("state", NO_SELECTION);
        assertEquals(NO_SELECTION, model.state());

        assertTrue(model.selection().isEmpty());
    }

    @DisplayName(
            "[Task 2C] GIVEN a model in the SELECTING state, WHEN a point is added, THEN the model "
                    + "will remain in the SELECTING state, AND listeners will be notified that the "
                    + "selection has changed, AND the selection will end with a straight line segment to "
                    + "the new point, AND the model's last point will be the provided point.")
    @Test
    void testAppend() {
        // Set up the test scenario
        SelectionModel model = new PointToPointSelectionModel(false);
        model.addPoint(new Point(0, 0));

        // Only listen for events after we are done with test setup
        PclTester observer = new PclTester();
        model.addPropertyChangeListener(observer);

        // Perform the test action
        Point newPoint = new Point(1, 2);
        model.addPoint(newPoint);

        // Verify the consequences
        observer.assertNotChanged("state");
        assertEquals(SELECTING, model.state());

        observer.assertChanged("selection");
        assertEquals(1, model.selection().size());
        PolyLine lastSegment = model.selection().getLast();
        // A straight segment should only have two points
        assertEquals(2, lastSegment.size());
        assertEquals(newPoint, lastSegment.end());

        assertEquals(newPoint, model.lastPoint());
    }

    @DisplayName(
            "[Task 2D] GIVEN a model whose selection is currently non-empty, WHEN a live wire is "
                    + "requested to a location, THEN it will return a straight "
                    + "line segment from its *last* point to the location.")
    @Test
    void testLiveWireNonEmpty() {
        // Set up the test scenario
        SelectionModel model = new PointToPointSelectionModel(false);
        Point startPoint = new Point(0, 0);
        model.addPoint(startPoint);
        Point midPoint = new Point(0, 1);
        model.addPoint(midPoint);
        Point lastPoint = new Point(1, 1);
        model.addPoint(lastPoint);

        // Perform the test action
        Point mouseLocation = new Point(1, 2);
        PolyLine wire = model.liveWire(mouseLocation);

        // Verify the consequences
        PolyLine expectedWire = new PolyLine(lastPoint, mouseLocation);
        assertEquals(expectedWire, wire);
    }

    @DisplayName(
            "[Task 2F] GIVEN a selection still selecting, WHEN an undo is requested, "
                    + "THEN its state will remain unchanged (still selecting), "
                    + "AND there will be no state change notification"
                    + "AND its selection path will have one fewer segment, ending at its previous "
                    + "penultimate point, "
                    + "AND listeners will be notified that the selection has changed"
                    + "AND its set of points will have one fewer point, with the last point being the "
                    + "previous penultimate point")
    @Test
    void testUndoSelecting() {
        // Set up the test scenario
        PointToPointSelectionModel model = new PointToPointSelectionModel(false);
        model.addPoint(new Point(0, 0));
        model.addPoint(new Point(10, 0));
        model.addPoint(new Point(10, 10));

        // Only listen for events after we are done with test setup
        PclTester observer = new PclTester();
        model.addPropertyChangeListener(observer);

        // Perform the test action
        model.undo();

        // Verify the consequences
        observer.assertNotChanged("state");
        assertEquals(SELECTING, model.state());

        observer.assertChanged("selection");
        assertEquals(1, model.selection().size());
        assertEquals(new Point(10, 0), model.lastPoint());
    }

    @DisplayName("GIVEN a model in the SELECTING state with a non-empty selection path, WHEN the "
            + "selection is finished, THEN it will transition to the SELECTED state, notifying "
            + "listeners that its 'state' property has changed, AND its selection path will have "
            + "one additional segment, ending at its start point, AND listeners will be notified "
            + "that its selection has changed")
    @Test
    void testFinishSelection() {
        // Set up the test scenario
        PointToPointSelectionModel model = new PointToPointSelectionModel(false);
        model.addPoint(new Point(0, 0));
        model.addPoint(new Point(10, 0));
        model.addPoint(new Point(10, 10));
        model.addPoint(new Point(0, 10));

        // Only listen for events after we are done with test setup
        PclTester observer = new PclTester();
        model.addPropertyChangeListener(observer);

        // Perform the test action
        model.finishSelection();

        // Verify the consequences
        observer.assertChangedTo("state", SELECTED);
        assertEquals(SELECTED, model.state());

        observer.assertChanged("selection");
        assertEquals(4, model.selection().size());
        assertEquals(new Point(0, 0), model.lastPoint());
    }

    // Now that we've tested `finishSelection()`, we can define a helper method that uses it.

    /**
     * Return a selection model in the SELECTED state whose selection path consists of 4
     * straight-line segments forming a square.  The path starts and ends at (0,0), the first
     * segments connects the start to (10,0), and the last segment connects (0,10) back to the
     * start.
     */
    static PointToPointSelectionModel makeSquareSelection() {
        PointToPointSelectionModel model = new PointToPointSelectionModel(false);
        model.addPoint(new Point(0, 0));
        model.addPoint(new Point(10, 0));
        model.addPoint(new Point(10, 10));
        model.addPoint(new Point(0, 10));
        model.finishSelection();
        return model;
    }

    @DisplayName(
            "[Task 2E] GIVEN a selection, WHEN an undo is requested, THEN it will transition to the "
                    + "SELECTING state, notifying listeners that its 'state' property has changed, AND its "
                    + "selection path will have one fewer segment, ending at its previous penultimate "
                    + "point, AND listeners will be notified that its selection has changed.")
    @Test
    void testUndoSelected() {
        // Set up the test scenario
        SelectionModel model = makeSquareSelection();

        // Only listen for events after we are done with test setup
        PclTester observer = new PclTester();
        model.addPropertyChangeListener(observer);

        // Perform the test action
        model.undo();

        // Verify the consequences
        observer.assertChangedTo("state", SELECTING);
        assertEquals(SELECTING, model.state());

        observer.assertChanged("selection");
        assertEquals(3, model.selection().size());
        assertEquals(new Point(0, 10), model.lastPoint());
    }

    /* Tests of movePoint() */

    @DisplayName(
            "[Task 4C] GIVEN a selection, WHEN a point in the middle of the selection path is moved, "
                    + "THEN the two segments joined at that point will have their start or end moved to "
                    + "the new location as appropriate.")
    @Test
    void testMovePointMiddle() {
        SelectionModel model = makeSquareSelection();
        PclTester observer = new PclTester();
        model.addPropertyChangeListener(observer);

        model.movePoint(1, new Point(11, 12));
        observer.assertChanged("selection");
        PolyLine beforeSegment = model.selection().get(0);
        PolyLine afterSegment = model.selection().get(1);
        assertEquals(new Point(0, 0), beforeSegment.start());
        assertEquals(new Point(11, 12), beforeSegment.end());
        assertEquals(new Point(11, 12), afterSegment.start());
        assertEquals(new Point(10, 10), afterSegment.end());

        model.movePoint(0, new Point(5, 6));
        observer.assertChanged("selection");
        beforeSegment = model.selection().get(0);
        afterSegment = model.selection().get(1);
        PolyLine finalSegment = model.selection().get(3);
        assertEquals(new Point(5, 6), beforeSegment.start());
        assertEquals(new Point(11, 12), beforeSegment.end());
        assertEquals(new Point(5, 6), finalSegment.end());
        assertEquals(new Point(0, 10), finalSegment.start());
    }

    @DisplayName(
            "[Task 4C] GIVEN a selection, WHEN a point at the start of the selection path is moved, "
                    + "THEN the two segments joined at that point will have their start or end moved to "
                    + "the new location as appropriate.")
    @Test
    void testMovePointStart() {
        SelectionModel model = makeSquareSelection();
        PclTester observer = new PclTester();
        model.addPropertyChangeListener(observer);

        model.movePoint(0, new Point(7, 8));
        observer.assertChanged("selection");
        PolyLine beforeSegment = model.selection().get(3);
        PolyLine afterSegment = model.selection().get(0);
        assertEquals(new Point(0, 10), beforeSegment.start());
        assertEquals(new Point(7, 8), beforeSegment.end());
        assertEquals(new Point(7, 8), afterSegment.start());
        assertEquals(new Point(10, 0), afterSegment.end());
    }

    @DisplayName(
            "[Task 4C] GIVEN a selection, WHEN a point at the end of the selection path is moved, "
                    + "THEN the two segments joined at that point will have their start or end moved to "
                    + "the new location as appropriate.")
    @Test
    void testMovePointEnd() {
        SelectionModel model = makeSquareSelection();
        PclTester observer = new PclTester();
        model.addPropertyChangeListener(observer);

        model.movePoint(3, new Point(7, 8));
        observer.assertChanged("selection");
        PolyLine beforeSegment = model.selection().get(2);
        PolyLine afterSegment = model.selection().get(3);
        assertEquals(new Point(10, 10), beforeSegment.start());
        assertEquals(new Point(7, 8), beforeSegment.end());
        assertEquals(new Point(7, 8), afterSegment.start());
        assertEquals(new Point(0, 0), afterSegment.end());
    }

    /* Tests of closestPoint() */

    @DisplayName(
            "[Task 4D] GIVEN a selection (with no duplicate control points), WHEN querying for the "
                    + "closest point to a location equal to one of the control points, THEN the index of "
                    + "that control point will be returned.")
    @Test
    void testClosestPointCentered() {
        SelectionModel model = makeSquareSelection();
        assertEquals(1, model.closestPoint(new Point(10, 0), 4));
    }

    @DisplayName(
            "[Task 4D] GIVEN a selection, WHEN querying for the closest point to a location farther to "
                    + "all of the control points than the max distance, THEN -1 will be returned.")
    @Test
    void testClosestPointTooFar() {
        SelectionModel model = makeSquareSelection();
        assertEquals(-1, model.closestPoint(new Point(100, -100), 9));
    }

    @DisplayName(
            "[Task 4E] GIVEN a selection, WHEN querying for the closest point to a location near "
                    + "to one of the control points, THEN the index of "
                    + "that control point will be returned.")
    @Test
    void testClosestPoint() {
        SelectionModel model = makeSquareSelection();
        assertEquals(2, model.closestPoint(new Point(11, 11), 2));
    }

} // class PointToPointSelectionModelTest
