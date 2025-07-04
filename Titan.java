package contest;

import robocode.*;
import static robocode.util.Utils.normalRelativeAngleDegrees;
import static robocode.util.Utils.normalRelativeAngle;
import java.awt.Color;
import java.awt.geom.Point2D;
import java.util.HashMap;
import java.util.Map;

public class Titan extends AdvancedRobot {
    private boolean movingForward = true;
    private double moveAngle = 45;
    private Map<String, ScannedRobotEvent> enemies = new HashMap<>();
    private String lockTarget = null;

    public void run() {
        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        setAdjustRadarForRobotTurn(true);
        setColors(Color.DARK_GRAY, Color.BLACK, Color.RED);

        while (true) {
            if (getOthers() > 1) {
                setTurnRadarRightRadians(Double.POSITIVE_INFINITY);
            }

            ScannedRobotEvent target = null;
            double minDistance = Double.MAX_VALUE;

            for (ScannedRobotEvent e : enemies.values()) {
                if (lockTarget != null && e.getName().equals(lockTarget)) {
                    target = e;
                    break;
                }
                if (e.getDistance() < minDistance) {
                    minDistance = e.getDistance();
                    target = e;
                }
            }

            if (target != null) {
                aimAndFire(target);
            }

            // Nếu chỉ còn Crazy thì đứng yên và bắn chính xác
            if (getOthers() == 1 && target != null && target.getName().contains("Crazy")) {
                setAhead(0);
                setTurnRight(0);
            } else {
                moveArcPattern();
            }

            execute();
        }
    }

    public void onScannedRobot(ScannedRobotEvent e) {
        enemies.put(e.getName(), e);

        if (getOthers() == 1) {
            double absBearing = Math.toRadians(getHeading() + e.getBearing());
            double radarTurn = normalRelativeAngle(absBearing - getRadarHeadingRadians());
            setTurnRadarRightRadians(radarTurn * 2);
        }
    }

    private void aimAndFire(ScannedRobotEvent e) {
        double absBearing = Math.toRadians(getHeading() + e.getBearing());
        double enemyX = getX() + e.getDistance() * Math.sin(absBearing);
        double enemyY = getY() + e.getDistance() * Math.cos(absBearing);
        double enemyHeading = Math.toRadians(e.getHeading());
        double enemyVelocity = e.getVelocity();

        double bulletPower = getEnergy() < 15 ? 1 : 3;
        if (e.getName().contains("Crazy")) bulletPower = 1;
        double bulletSpeed = 20 - 3 * bulletPower;

        double targetX = enemyX;
        double targetY = enemyY;

        // Nếu là Crazy, dùng linear prediction đơn giản
        if (e.getName().contains("Crazy")) {
            double deltaTime = 0;
            while ((++deltaTime) * bulletSpeed < Point2D.distance(getX(), getY(), targetX, targetY)) {
                targetX += Math.sin(enemyHeading) * enemyVelocity;
                targetY += Math.cos(enemyHeading) * enemyVelocity;

                targetX = Math.max(18, Math.min(getBattleFieldWidth() - 18, targetX));
                targetY = Math.max(18, Math.min(getBattleFieldHeight() - 18, targetY));
            }
        } else {
            // Với robot khác, dùng dự đoán trục X hoặc Y
            double Vx = enemyVelocity * Math.sin(enemyHeading);
            double Vy = enemyVelocity * Math.cos(enemyHeading);

            if (Math.abs(Vx) < 1e-6) {
                double dx = enemyX - getX();
                double dy = enemyY - getY();
                double a = bulletSpeed * bulletSpeed - Vy * Vy;
                double b = -2 * dy * Vy;
                double c = -dx * dx - dy * dy;
                double t = solveQuadraticTime(a, b, c);
                if (t > 0) targetY = enemyY + Vy * t;
            } else if (Math.abs(Vy) < 1e-6) {
                double dx = enemyX - getX();
                double dy = enemyY - getY();
                double a = bulletSpeed * bulletSpeed - Vx * Vx;
                double b = -2 * dx * Vx;
                double c = -dx * dx - dy * dy;
                double t = solveQuadraticTime(a, b, c);
                if (t > 0) targetX = enemyX + Vx * t;
            }
        }

        targetX = Math.max(18, Math.min(getBattleFieldWidth() - 18, targetX));
        targetY = Math.max(18, Math.min(getBattleFieldHeight() - 18, targetY));

        double angleToTarget = Math.toDegrees(Math.atan2(targetX - getX(), targetY - getY()));
        double gunTurn = normalRelativeAngleDegrees(angleToTarget - getGunHeading());

        setTurnGunRight(gunTurn);

        if (getGunHeat() == 0 && Math.abs(gunTurn) < 5) {
            setFire(bulletPower);
        }
    }

    private double solveQuadraticTime(double a, double b, double c) {
        if (Math.abs(a) < 1e-6) {
            if (Math.abs(b) < 1e-6) return -1;
            return -c / b;
        }
        double discriminant = b * b - 4 * a * c;
        if (discriminant < 0) return -1;
        double sqrtD = Math.sqrt(discriminant);
        double t1 = (-b + sqrtD) / (2 * a);
        double t2 = (-b - sqrtD) / (2 * a);
        double t = Math.min(t1, t2);
        if (t < 0) t = Math.max(t1, t2);
        return t > 0 ? t : -1;
    }

    private void moveArcPattern() {
        double margin = 150;
        double x = getX();
        double y = getY();
        double battlefieldWidth = getBattleFieldWidth();
        double battlefieldHeight = getBattleFieldHeight();

        boolean nearWall = x < margin || x > battlefieldWidth - margin || y < margin || y > battlefieldHeight - margin;
        if (nearWall) {
            moveAngle = -moveAngle;
        }

        setTurnRight(moveAngle);
        if (movingForward) {
            setAhead(100);
        } else {
            setBack(100);
        }
    }

    public void onHitWall(HitWallEvent e) {
        movingForward = !movingForward;
        moveAngle = -moveAngle;
    }

    public void onHitRobot(HitRobotEvent e) {
        if (!e.isMyFault()) {
            movingForward = !movingForward;
            moveAngle = -moveAngle;
        }
    }

    public void onHitByBullet(HitByBulletEvent e) {
        movingForward = !movingForward;
        moveAngle = -moveAngle;
    }

    public void onRobotDeath(RobotDeathEvent e) {
        enemies.remove(e.getName());
        if (lockTarget != null && e.getName().equals(lockTarget)) {
            lockTarget = null;
        }
    }
}
