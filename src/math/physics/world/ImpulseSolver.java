package math.physics.world;

import math.collision.manifold.CollisionManifold;
import math.collision.manifold.CollisionPoint;
import math.physics.body.BodyType;
import math.physics.body.RigidBody;

/**
 * Risolve le collisioni tra RigidBody usando il metodo degli impulsi.
 *
 * Pipeline per ogni punto di contatto del CollisionManifold:
 *   1. Velocità relativa al punto di contatto (lineare + angolare)
 *   2. Impulso normale  — gestisce rimbalzo (restituzione)
 *   3. Impulso tangenziale — attrito di Coulomb
 *   4. Correzione posizionale Baumgarte — previene compenetrazione
 *
 * Convenzione normale: vNormal punta da A verso B.
 * L'impulso j > 0 separa i corpi: A riceve -j·n, B riceve +j·n.
 */
public class ImpulseSolver {

    // Fattore correzione posizionale Baumgarte [0.1 – 0.8]
    private static final double BAUMGARTE        = 0.2;
    // Tolleranza penetrazione prima di correggere (evita jitter)
    private static final double PENETRATION_SLOP = 0.005;

    /**
     * Risolve la collisione tra mBodyA e mBodyB data dal manifold.
     * Non alloca oggetti — tutte le strutture sono pre-allocate o locali.
     */
    public void resolve(RigidBody mBodyA, RigidBody mBodyB,
                        CollisionManifold mManifold) {

        boolean bStaticA = mBodyA.getType() != BodyType.DYNAMIC;
        boolean bStaticB = mBodyB.getType() != BodyType.DYNAMIC;
        // Entrambi non dinamici: nessuna risposta fisica
        if (bStaticA && bStaticB) return;

        int nCount = mManifold.getCount();
        if (nCount == 0) return;

        double fNx = mManifold.getNormal().getX();
        double fNy = mManifold.getNormal().getY();

        // Proprietà materiali combinati:
        double fRestitution = Math.min(mBodyA.getRestitution(), mBodyB.getRestitution());
        double fFriction    = Math.sqrt(mBodyA.getFriction() * mBodyB.getFriction());

        double fInvMassA    = mBodyA.getInvMass();
        double fInvMassB    = mBodyB.getInvMass();
        double fInvInertiaA = mBodyA.getInvInertia();
        double fInvInertiaB = mBodyB.getInvInertia();

        // Distribuzione impulso su più punti di contatto
        double fInvCount = 1.0 / nCount;

        for (int i = 0; i < nCount; i++) {
            CollisionPoint mPoint = mManifold.getPoint(i);
            double fPx    = mPoint.getPoint().getX();
            double fPy    = mPoint.getPoint().getY();
            double fDepth = mPoint.getDepth();

            // Bracci momento: vettore centro→punto contatto
            double rAx = fPx - mBodyA.getPosition().getX();
            double rAy = fPy - mBodyA.getPosition().getY();
            double rBx = fPx - mBodyB.getPosition().getX();
            double rBy = fPy - mBodyB.getPosition().getY();

            // Velocità al punto di contatto = v_lin + ω × r
            // In 2D: ω × r = (-ω·ry, ω·rx)
            double fOmA = mBodyA.getAngularVelocity();
            double fOmB = mBodyB.getAngularVelocity();

            double fVRelX = (mBodyB.getVelocity().getX() - fOmB * rBy)
                          - (mBodyA.getVelocity().getX() - fOmA * rAy);
            double fVRelY = (mBodyB.getVelocity().getY() + fOmB * rBx)
                          - (mBodyA.getVelocity().getY() + fOmA * rAx);

            // Componente della velocità relativa lungo la normale
            double fVRelN = fVRelX * fNx + fVRelY * fNy;

            // Corpi in separazione: nessun impulso necessario
            if (fVRelN > 0.0) continue;

            // Cross products r×n (scalare in 2D: r.x*n.y - r.y*n.x)
            double fRAxN = rAx * fNy - rAy * fNx;
            double fRBxN = rBx * fNy - rBy * fNx;

            double fDenomN = fInvMassA + fInvMassB
                    + fRAxN * fRAxN * fInvInertiaA
                    + fRBxN * fRBxN * fInvInertiaB;

            if (fDenomN <= 0.0) continue;

            // Impulso normale: j = -(1+e)·vRel·n / denom  (distribuito sui punti)
            double fJ = -(1.0 + fRestitution) * fVRelN / fDenomN * fInvCount;

            // Applica impulso normale (include contributo angolare via applyImpulseAtPoint)
            if (!bStaticA) mBodyA.applyImpulseAtPoint(-fJ * fNx, -fJ * fNy, mPoint.getPoint());
            if (!bStaticB) mBodyB.applyImpulseAtPoint( fJ * fNx,  fJ * fNy, mPoint.getPoint());

            // ----------------------------------------------------------------
            // ATTRITO DI COULOMB (impulso tangenziale)
            // ----------------------------------------------------------------
            // Componente tangenziale della velocità relativa
            double fVTx = fVRelX - fVRelN * fNx;
            double fVTy = fVRelY - fVRelN * fNy;
            double fVTLen2 = fVTx * fVTx + fVTy * fVTy;

            if (fVTLen2 > 1e-16) {
                double fInvVTLen = 1.0 / Math.sqrt(fVTLen2);
                double fTx = fVTx * fInvVTLen;
                double fTy = fVTy * fInvVTLen;

                double fRAxT = rAx * fTy - rAy * fTx;
                double fRBxT = rBx * fTy - rBy * fTx;

                double fDenomT = fInvMassA + fInvMassB
                        + fRAxT * fRAxT * fInvInertiaA
                        + fRBxT * fRBxT * fInvInertiaB;

                if (fDenomT > 0.0) {
                    double fVRelT = fVRelX * fTx + fVRelY * fTy;
                    double fJT = -fVRelT / fDenomT * fInvCount;

                    // Clamp di Coulomb: |jT| ≤ μ·|j|
                    double fMaxFric = fFriction * Math.abs(fJ);
                    if (fJT >  fMaxFric) fJT =  fMaxFric;
                    if (fJT < -fMaxFric) fJT = -fMaxFric;

                    if (!bStaticA) mBodyA.applyImpulseAtPoint(-fJT * fTx, -fJT * fTy, mPoint.getPoint());
                    if (!bStaticB) mBodyB.applyImpulseAtPoint( fJT * fTx,  fJT * fTy, mPoint.getPoint());
                }
            }

            // ----------------------------------------------------------------
            // CORREZIONE POSIZIONALE BAUMGARTE
            // Sposta i corpi fuori dalla compenetrazione senza modificare velocità.
            // ----------------------------------------------------------------
            double fTotalInvMass = fInvMassA + fInvMassB;
            if (fTotalInvMass > 0.0) {
                double fCorrMag = Math.max(fDepth - PENETRATION_SLOP, 0.0)
                        * BAUMGARTE / fTotalInvMass;
                double fCorrX = fCorrMag * fNx;
                double fCorrY = fCorrMag * fNy;

                if (!bStaticA) {
                    mBodyA.getPosition().set(
                            mBodyA.getPosition().getX() - fInvMassA * fCorrX,
                            mBodyA.getPosition().getY() - fInvMassA * fCorrY
                    );
                    mBodyA.getShape().setCenter(mBodyA.getPosition());
                }
                if (!bStaticB) {
                    mBodyB.getPosition().set(
                            mBodyB.getPosition().getX() + fInvMassB * fCorrX,
                            mBodyB.getPosition().getY() + fInvMassB * fCorrY
                    );
                    mBodyB.getShape().setCenter(mBodyB.getPosition());
                }
            }
        }
    }
}
