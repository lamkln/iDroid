// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroidcompleted.panel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * What the panel shows while iOS is not there yet, and what this project is: iOS inside
 * Android. An Android robot stands there and holds up a hand; a white apple drops into
 * it; the robot tips its head open like a lid and throws the checkmark in, the lid shuts,
 * and the checkmark shows on the robot's belly, where it stays (the app's icon is this
 * picture, tools/gen_logo.py).
 *
 * The robot is Google's, without its legs (the Android robot is reproduced or modified
 * from work created and shared by Google and used according to terms described in the
 * Creative Commons 3.0 Attribution License). The checkmark is iDroid Completed's own drawing.
 *
 * The picture is a function of the time alone and is drawn in its own units: the robot
 * is WIDTH wide with its arms, its middle at x = 0, y grows downwards.
 */
final class BootAnimation {
    /** Seconds after which the story has been told; from then on the picture only idles. */
    static final float INTRO = 4.3f;
    /** The robot's width and how far it reaches above and below the origin. */
    static final float WIDTH = 232, TOP = -150, BOTTOM = 74;

    private static final int WHITE = 0xFFF5F5F7, GREEN = 0xFF34C878;

    // The story, in seconds.
    private static final float ROBOT_IN = 0.5f;                       // the robot has faded in
    private static final float RAISE = 0.5f, RAISED = 0.95f;          // it holds up its left hand
    private static final float APPLE_IN = 0.65f, CATCH = 1.05f;       // an apple drops into it
    private static final float LOOK = 0.8f;                           // the robot sees it
    private static final float OPEN = 1.5f, OPENED = 1.9f;            // tips its head open
    private static final float WIND = 1.72f, FLICK = 1.87f;           // the hand dips, then flicks
    private static final float HOP = 1.95f, SWALLOWED = 2.5f;         // the apple flies in
    private static final float SHUT = 2.5f, SHUT_END = 2.7f;          // the lid drops
    private static final float SHOW = 3.1f, SHOWN = 3.7f;             // the apple shows on the belly
    private static final float[] BLINKS = {1.3f, 3.95f};
    private static final float BLINK_EVERY = 4.2f, BREATH = 2.8f;     // while it waits

    // The robot: a body, flat on top and round below, an arm on either side of it, and
    // over a gap its head: half a disc with two eyes and two antennae. The head is hinged
    // at its right corner.
    private static final float HALF = 84, BODY_TOP = -44, CORNER = 34, HEAD_Y = -52;
    private static final float ARM_X = 104, ARM = 24, ARM_BOTTOM = 40, ARMS_UP = 26;  // degrees, when the lid is
    // The left arm's turn holding the apple and at the throw (degrees, outwards and up),
    // from the shoulder to the hand's middle, and where the apple's origin is from there.
    private static final float HOLD = 135, THROWN = 160, ARM_LENGTH = 60, ON_HAND_X = 10, ON_HAND_Y = -53;
    private static final float EYE_X = 37, EYE_Y = -90, EYE = 8.8f;
    private static final float ANTENNA_X = 40, ANTENNA_Y = -119, ANTENNA_TIP_X = 56.4f, ANTENNA_TIP_Y = -149.9f;
    private static final float ANTENNA_WIDTH = 8.4f;
    private static final float LID_OPEN = 62;                         // degrees
    // The checkmark is drawn ~200 wide around its own origin and shown at this scale: the
    // height it drops from, the point its flight bends towards, and its place on the belly.
    private static final float MARK_SCALE = 0.47f;
    private static final float DROP_Y = -330, OVER_X = -50, OVER_Y = -330, BELLY_X = 0, BELLY_Y = 22;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path body = new Path(), mark = new Path();

    BootAnimation() {
        body.addRoundRect(-HALF, BODY_TOP, HALF, BOTTOM, new float[] {0, 0, 0, 0, CORNER, CORNER, CORNER, CORNER},
                Path.Direction.CW);
        mark.moveTo(-72, 8);
        mark.lineTo(-28, 52);
        mark.lineTo(80, -60);
        mark.lineTo(62, -78);
        mark.lineTo(-28, 18);
        mark.lineTo(-90, -44);
        mark.close();
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(ANTENNA_WIDTH);
    }

    /** Draws the picture at `t` seconds, its origin at (cx, cy), `unit` pixels to a unit. */
    void draw(Canvas c, float cx, float cy, float unit, float t) {
        c.save();
        c.translate(cx, cy);
        c.scale(unit, unit);

        // From the back: the apple on its way (it goes in behind the body's front), the
        // robot, the apple on its belly.
        if (t >= APPLE_IN && t < SWALLOWED) drawApproach(c, t);
        float in = cubicOut(seg(t, 0, ROBOT_IN));
        float grow = 0.94f + 0.06f * in, gulp = ring(t - SHUT_END, 7, 16);
        c.scale(grow * (1 + 0.035f * gulp), grow * (1 - 0.05f * gulp), 0, BOTTOM);  // on its feet; it gulps
        int green = (int) (255 * in);
        drawHead(c, t, green);
        fill.setColor(GREEN);
        fill.setAlpha(green);
        c.drawPath(body, fill);
        // The left arm catches and throws; the right one goes up with the lid and comes
        // down as it shuts.
        float up = ARMS_UP * backOut(seg(t, OPEN, OPENED)) * (1 - smooth(seg(t, SHUT, SHUT_END + 0.25f)));
        for (int side = -1; side <= 1; side += 2) {
            c.save();
            c.rotate(side < 0 ? leftArm(t) : -up, side * ARM_X, BODY_TOP + ARM / 2);
            c.drawRoundRect(side * ARM_X - ARM / 2, BODY_TOP, side * ARM_X + ARM / 2, ARM_BOTTOM, ARM / 2, ARM / 2, fill);
            c.restore();
        }
        if (t >= SHOW) {
            float breath = t < INTRO ? 0 : 0.5f - 0.5f * cos(TAU * (t - INTRO) / BREATH);  // it glows and dims a little
            drawMark(c, BELLY_X, BELLY_Y, lerp(0.7f, 1, backOut(seg(t, SHOW, SHOWN))), 0,
                    smooth(seg(t, SHOW, SHOW + 0.3f)) * (1 - 0.22f * breath));
        }
        c.restore();
    }

    /** The apple before it is inside: it drops into the raised hand, sits there, then flies in along a curve. */
    private void drawApproach(Canvas c, float t) {
        float x, y, turn = 0;
        if (t < CATCH) {
            x = handX(CATCH);
            y = lerp(DROP_Y, handY(CATCH), seg(t, APPLE_IN, CATCH) * seg(t, APPLE_IN, CATCH));
        } else if (t < HOP) {
            x = handX(t);
            y = handY(t);
        } else {
            float u = seg(t, HOP, SWALLOWED), v = 1 - u, x0 = handX(HOP), y0 = handY(HOP);
            x = v * v * x0 + 2 * u * v * OVER_X + u * u * BELLY_X;
            y = v * v * y0 + 2 * u * v * OVER_Y + u * u * BELLY_Y;
            turn = -24 * sin(TAU / 2 * u);
        }
        drawMark(c, x, y, 1, turn, smooth(seg(t, APPLE_IN, APPLE_IN + 0.2f)));
    }

    /** The left arm's turn, clockwise (outwards and up): it raises the hand, catches, dips and throws. */
    private static float leftArm(float t) {
        if (t < WIND) {
            float dt = t - CATCH;
            float knock = dt >= 0 && dt < 0.6f ? -14 * (float) Math.exp(-6 * dt) * sin(14 * dt) : 0;
            return HOLD * backOut(seg(t, RAISE, RAISED)) + knock;
        }
        if (t < FLICK) return HOLD - 12 * smooth(seg(t, WIND, FLICK));
        if (t < HOP) return lerp(HOLD - 12, THROWN, smooth(seg(t, FLICK, HOP)));
        return THROWN * (1 - smooth(seg(t, HOP, SHUT_END)));
    }

    /** Where the apple's origin is while it sits on the left hand. */
    private static float handX(float t) {
        return -ARM_X - ARM_LENGTH * sin(leftArm(t) * TAU / 360) + ON_HAND_X;
    }

    private static float handY(float t) {
        return BODY_TOP + ARM / 2 + ARM_LENGTH * cos(leftArm(t) * TAU / 360) + ON_HAND_Y;
    }

    private void drawMark(Canvas c, float x, float y, float scale, float turn, float opacity) {
        c.save();
        c.translate(x, y);
        c.rotate(turn);
        c.scale(MARK_SCALE * scale, MARK_SCALE * scale);
        fill.setColor(WHITE);
        fill.setAlpha((int) (255 * opacity));
        c.drawPath(mark, fill);
        c.restore();
    }

    private void drawHead(Canvas c, float t, int alpha) {
        // The lid: up with a swing, down fast, and it rattles as it lands.
        float lid = LID_OPEN * backOut(seg(t, OPEN, OPENED));
        if (t >= SHUT) {
            float u = seg(t, SHUT, SHUT_END), dt = t - SHUT_END;
            lid = LID_OPEN * (1 - u * u);
            if (dt > 0 && dt < 0.5f) lid = 5 * (float) Math.exp(-9 * dt) * Math.abs(sin(17 * dt));
        }
        // Its eyes go to the apple while it is out there, and shut for a blink now and then.
        float look = smooth(seg(t, LOOK, LOOK + 0.2f)) * (1 - smooth(seg(t, HOP + 0.2f, SWALLOWED)));
        float blink = t < INTRO ? 1 : Math.abs((t - INTRO) % BLINK_EVERY - BLINK_EVERY / 2);
        for (float at : BLINKS) blink = Math.min(blink, Math.abs(t - at));
        float open = blink < 0.08f ? smooth(blink / 0.08f) : 1;

        c.save();
        c.rotate(lid, HALF, HEAD_Y);
        fill.setColor(GREEN);
        fill.setAlpha(alpha);
        c.drawArc(-HALF, HEAD_Y - HALF, HALF, HEAD_Y + HALF, 180, 180, true, fill);  // the upper half of a disc
        stroke.setColor(GREEN);
        stroke.setAlpha(alpha);
        c.drawLine(-ANTENNA_X, ANTENNA_Y, -ANTENNA_TIP_X, ANTENNA_TIP_Y, stroke);
        c.drawLine(ANTENNA_X, ANTENNA_Y, ANTENNA_TIP_X, ANTENNA_TIP_Y, stroke);
        fill.setColor(WHITE);
        fill.setAlpha(alpha);
        for (int side = -1; side <= 1; side += 2) {
            float x = side * EYE_X - 4 * look, y = EYE_Y - 3 * look;
            c.drawOval(x - EYE, y - EYE * open, x + EYE, y + EYE * open, fill);
        }
        c.restore();
    }

    // ---- arithmetic ----

    private static final float TAU = (float) (2 * Math.PI);

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static float cos(float a) {
        return (float) Math.cos(a);
    }

    private static float lerp(float a, float b, float u) {
        return a + (b - a) * u;
    }

    /** How far `t` is through [from, to], from 0 to 1. */
    private static float seg(float t, float from, float to) {
        return Math.max(0, Math.min(1, (t - from) / (to - from)));
    }

    private static float smooth(float u) {
        return u * u * (3 - 2 * u);
    }

    private static float cubicOut(float u) {
        return 1 - (1 - u) * (1 - u) * (1 - u);
    }

    /** Arrives fast, overshoots and settles. */
    private static float backOut(float u) {
        float v = u - 1;
        return 1 + v * v * (2.7f * v + 1.7f);
    }

    /** What is left, `dt` seconds after a knock, of the swing it set off: 1 at first, dying away. */
    private static float ring(float dt, float damping, float speed) {
        return dt < 0 || dt > 0.8f ? 0 : (float) Math.exp(-damping * dt) * cos(speed * dt);
    }
}
