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
    private int moveDirection = 1;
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

            // Chọn mục tiêu gần nhất (trừ Crazy)
            if (lockTarget == null) {
                ScannedRobotEvent closest = null;
                double minDist = Double.MAX_VALUE;

                for (ScannedRobotEvent e : enemies.values()) {
                    if ((!e.getName().contains("Crazy")||(e.getName().contains("Crazy") && getOthers() == 1)) && e.getDistance() < minDist) {
                        minDist = e.getDistance();
                        closest = e;
                    }
                }

                if (closest != null) {
                    lockTarget = closest.getName();
                }
            }

            ScannedRobotEvent target = enemies.get(lockTarget);

            if (target != null) {
                aimAndFire(target);
                orbitTarget(target); // di chuyển theo hình tròn quanh mục tiêu
            } else {
                moveArcPattern(); // fallback nếu chưa có target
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

        double distance = e.getDistance();
        double energy = getEnergy();
        double bulletPower = energy < 15 ? 1 : Math.min(Math.max(1, 600 / distance), 3);
        if (e.getName().contains("Crazy")) bulletPower = 1;

        double bulletSpeed = 20 - 3 * bulletPower;
        double targetX = enemyX;
        double targetY = enemyY;

        double Vx = enemyVelocity * Math.sin(enemyHeading);
        double Vy = enemyVelocity * Math.cos(enemyHeading);

        if (enemyVelocity == 0) {
            targetX = enemyX;
            targetY = enemyY;
        } else if (Math.abs(Vx) < 1e-6 || Math.abs(Vy) < 1e-6) {
            double dx = enemyX - getX();
            double dy = enemyY - getY();
            if (Math.abs(Vx) < 1e-6) {
                double t = solveQuadraticTime(bulletSpeed * bulletSpeed - Vy * Vy, -2 * dy * Vy, -dx * dx - dy * dy);
                if (t > 0) targetY = enemyY + Vy * t;
            } else {
                double t = solveQuadraticTime(bulletSpeed * bulletSpeed - Vx * Vx, -2 * dx * Vx, -dx * dx - dy * dy);
                if (t > 0) targetX = enemyX + Vx * t;
            }
        } else {
            double t = 0;
            while ((++t) * bulletSpeed < Point2D.distance(getX(), getY(), targetX, targetY)) {
                targetX = enemyX + Vx * t;
                targetY = enemyY + Vy * t;
                targetX = Math.max(18, Math.min(getBattleFieldWidth() - 18, targetX));
                targetY = Math.max(18, Math.min(getBattleFieldHeight() - 18, targetY));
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

    private void orbitTarget(ScannedRobotEvent e) {
        double angle = normalRelativeAngleDegrees(e.getBearing() + 90 - (15 * moveDirection));
        setTurnRight(angle);
        if (movingForward) {
            setAhead(150);
        } else {
            setBack(150);
        }
    }

    private double solveQuadraticTime(double a, double b, double c) {
        if (Math.abs(a) < 1e-6) return Math.abs(b) < 1e-6 ? -1 : -c / b;
        double d = b * b - 4 * a * c;
        if (d < 0) return -1;
        double sqrtD = Math.sqrt(d);
        double t1 = (-b + sqrtD) / (2 * a);
        double t2 = (-b - sqrtD) / (2 * a);
        double t = Math.min(t1, t2);
        if (t < 0) t = Math.max(t1, t2);
        return t > 0 ? t : -1;
    }

    private void moveArcPattern() {
        double margin = 200;
        double x = getX();
        double y = getY();
        double w = getBattleFieldWidth();
        double h = getBattleFieldHeight();

        boolean nearWall = x < margin || x > w - margin || y < margin || y > h - margin;
        if (nearWall) {
            moveAngle = -moveAngle;
        }

        setTurnRight(moveAngle);
        if (movingForward) setAhead(100);
        else setBack(100);
    }

    public void onHitWall(HitWallEvent e) {
        movingForward = !movingForward;
        moveDirection *= -1;
    }

    public void onHitRobot(HitRobotEvent e) {
        if (!e.isMyFault()) {
            movingForward = !movingForward;
            moveDirection *= -1;
        }
    }

    public void onHitByBullet(HitByBulletEvent e) {
        movingForward = !movingForward;
        moveDirection *= -1;
    }

    public void onRobotDeath(RobotDeathEvent e) {
        enemies.remove(e.getName());
        if (lockTarget != null && e.getName().equals(lockTarget)) {
            lockTarget = null;
        }
    }
}
