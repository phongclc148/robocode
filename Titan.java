package contest;

import robocode.*;
import static robocode.util.Utils.normalRelativeAngleDegrees;
import java.awt.Color;

public class Titan extends AdvancedRobot {
    private boolean movingForward = true;
    private double moveAngle = 45;
    private ScannedRobotEvent closestEnemy = null;
    private String lockTarget = null;

    public void run() {
        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        setAdjustRadarForRobotTurn(true);

        setColors(Color.DARK_GRAY, Color.BLACK, Color.RED); // Body, Gun, Radar

        while (true) {
            closestEnemy = null;
            setTurnRadarRight(360); // Quét toàn bản đồ
            moveArcPattern(); // Di chuyển hình cánh cung
            execute();
        }
    }

    public void onScannedRobot(ScannedRobotEvent e) {
        // Radar lock khi còn 1
        if (getOthers() == 1) {
            double radarTurn = normalRelativeAngleDegrees(getHeading() + e.getBearing() - getRadarHeading());
            setTurnRadarRight(radarTurn * 2);
        }

        // Lock Corner nếu phát hiện ra
        if (lockTarget == null && e.getName().toLowerCase().contains("corner")) {
            lockTarget = e.getName();
        }

        if ((closestEnemy == null || e.getDistance() < closestEnemy.getDistance())
                && (lockTarget == null || e.getName().equals(lockTarget))) {
            closestEnemy = e;
        }

        if (closestEnemy != null && e.getName().equals(closestEnemy.getName())) {
            aimAndFire(e);
        }
    }

    private void aimAndFire(ScannedRobotEvent e) {
        double absBearing = Math.toRadians(getHeading() + e.getBearing());
        double enemyX = getX() + e.getDistance() * Math.sin(absBearing);
        double enemyY = getY() + e.getDistance() * Math.cos(absBearing);
        double enemyHeading = Math.toRadians(e.getHeading());
        double enemyVelocity = e.getVelocity();

        double distance = e.getDistance();
        double bulletPower = (lockTarget != null && e.getName().equals(lockTarget)) ? 3 : Math.min(3, 400 / distance);
        bulletPower = distance < 200 ? 3 : bulletPower; // Bắn mạnh khi gần

        double bulletSpeed = 20 - 3 * bulletPower;
        double time = distance / bulletSpeed;

        if (getOthers() == 1 && !e.getName().toLowerCase().contains("walls")) {
            time *= 1.1; // Dự đoán xa hơn chút nếu còn 1
        }

        double futureX = enemyX + enemyVelocity * time * Math.sin(enemyHeading);
        double futureY = enemyY + enemyVelocity * time * Math.cos(enemyHeading);
        futureX = Math.max(18, Math.min(getBattleFieldWidth() - 18, futureX));
        futureY = Math.max(18, Math.min(getBattleFieldHeight() - 18, futureY));

        double angle = Math.toDegrees(Math.atan2(futureX - getX(), futureY - getY()));
        double gunTurn = normalRelativeAngleDegrees(angle - getGunHeading());
        setTurnGunRight(gunTurn);

        if (getGunHeat() == 0 && Math.abs(gunTurn) < 10) {
            setFire(bulletPower);
        }
    }

    private void moveArcPattern() {
        double margin = 80;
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
        if (lockTarget != null && e.getName().equals(lockTarget)) {
            lockTarget = null;
        }
    }
}
