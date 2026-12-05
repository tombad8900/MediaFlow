package com.airbnb.lottie.animation.content;

import android.graphics.Path;
import android.graphics.PointF;
import androidx.annotation.Nullable;
import com.airbnb.lottie.LottieDrawable;
import com.airbnb.lottie.LottieProperty;
import com.airbnb.lottie.animation.keyframe.BaseKeyframeAnimation;
import com.airbnb.lottie.model.KeyPath;
import com.airbnb.lottie.model.content.PolystarShape;
import com.airbnb.lottie.model.content.ShapeTrimPath;
import com.airbnb.lottie.model.layer.BaseLayer;
import com.airbnb.lottie.utils.MiscUtils;
import com.airbnb.lottie.value.LottieValueCallback;
import java.util.List;

/* loaded from: classes56.dex */
public class PolystarContent implements PathContent, BaseKeyframeAnimation.AnimationListener, KeyPathElementContent {
    private static final float POLYGON_MAGIC_NUMBER = 0.25f;
    private static final float POLYSTAR_MAGIC_NUMBER = 0.47829f;
    private final boolean hidden;

    @Nullable
    private final BaseKeyframeAnimation<?, Float> innerRadiusAnimation;

    @Nullable
    private final BaseKeyframeAnimation<?, Float> innerRoundednessAnimation;
    private boolean isPathValid;
    private final LottieDrawable lottieDrawable;
    private final String name;
    private final BaseKeyframeAnimation<?, Float> outerRadiusAnimation;
    private final BaseKeyframeAnimation<?, Float> outerRoundednessAnimation;
    private final BaseKeyframeAnimation<?, Float> pointsAnimation;
    private final BaseKeyframeAnimation<?, PointF> positionAnimation;
    private final BaseKeyframeAnimation<?, Float> rotationAnimation;
    private final PolystarShape.Type type;
    private final Path path = new Path();
    private CompoundTrimPathContent trimPaths = new CompoundTrimPathContent();

    public PolystarContent(LottieDrawable lottieDrawable, BaseLayer layer, PolystarShape polystarShape) {
        this.lottieDrawable = lottieDrawable;
        this.name = polystarShape.getName();
        this.type = polystarShape.getType();
        this.hidden = polystarShape.isHidden();
        this.pointsAnimation = polystarShape.getPoints().createAnimation();
        this.positionAnimation = polystarShape.getPosition().createAnimation();
        this.rotationAnimation = polystarShape.getRotation().createAnimation();
        this.outerRadiusAnimation = polystarShape.getOuterRadius().createAnimation();
        this.outerRoundednessAnimation = polystarShape.getOuterRoundedness().createAnimation();
        if (this.type == PolystarShape.Type.STAR) {
            this.innerRadiusAnimation = polystarShape.getInnerRadius().createAnimation();
            this.innerRoundednessAnimation = polystarShape.getInnerRoundedness().createAnimation();
        } else {
            this.innerRadiusAnimation = null;
            this.innerRoundednessAnimation = null;
        }
        layer.addAnimation(this.pointsAnimation);
        layer.addAnimation(this.positionAnimation);
        layer.addAnimation(this.rotationAnimation);
        layer.addAnimation(this.outerRadiusAnimation);
        layer.addAnimation(this.outerRoundednessAnimation);
        if (this.type == PolystarShape.Type.STAR) {
            layer.addAnimation(this.innerRadiusAnimation);
            layer.addAnimation(this.innerRoundednessAnimation);
        }
        this.pointsAnimation.addUpdateListener(this);
        this.positionAnimation.addUpdateListener(this);
        this.rotationAnimation.addUpdateListener(this);
        this.outerRadiusAnimation.addUpdateListener(this);
        this.outerRoundednessAnimation.addUpdateListener(this);
        if (this.type == PolystarShape.Type.STAR) {
            this.innerRadiusAnimation.addUpdateListener(this);
            this.innerRoundednessAnimation.addUpdateListener(this);
        }
    }

    @Override // com.airbnb.lottie.animation.keyframe.BaseKeyframeAnimation.AnimationListener
    public void onValueChanged() {
        invalidate();
    }

    private void invalidate() {
        this.isPathValid = false;
        this.lottieDrawable.invalidateSelf();
    }

    @Override // com.airbnb.lottie.animation.content.Content
    public void setContents(List<Content> contentsBefore, List<Content> contentsAfter) {
        for (int i = 0; i < contentsBefore.size(); i++) {
            Content content = contentsBefore.get(i);
            if ((content instanceof TrimPathContent) && ((TrimPathContent) content).getType() == ShapeTrimPath.Type.SIMULTANEOUSLY) {
                TrimPathContent trimPath = (TrimPathContent) content;
                this.trimPaths.addTrimPath(trimPath);
                trimPath.addListener(this);
            }
        }
    }

    @Override // com.airbnb.lottie.animation.content.PathContent
    public Path getPath() {
        if (this.isPathValid) {
            return this.path;
        }
        this.path.reset();
        if (this.hidden) {
            this.isPathValid = true;
            return this.path;
        }
        switch (this.type) {
            case STAR:
                createStarPath();
                break;
            case POLYGON:
                createPolygonPath();
                break;
        }
        this.path.close();
        this.trimPaths.apply(this.path);
        this.isPathValid = true;
        return this.path;
    }

    @Override // com.airbnb.lottie.animation.content.Content
    public String getName() {
        return this.name;
    }

    private void createStarPath() {
        float x;
        float y;
        double currentAngle;
        float points = this.pointsAnimation.getValue().floatValue();
        double currentAngle2 = Math.toRadians((this.rotationAnimation == null ? 0.0d : this.rotationAnimation.getValue().floatValue()) - 90.0d);
        float anglePerPoint = (float) (6.283185307179586d / points);
        float halfAnglePerPoint = anglePerPoint / 2.0f;
        float partialPointAmount = points - ((int) points);
        if (partialPointAmount != 0.0f) {
            currentAngle2 += (1.0f - partialPointAmount) * halfAnglePerPoint;
        }
        float outerRadius = this.outerRadiusAnimation.getValue().floatValue();
        float innerRadius = this.innerRadiusAnimation.getValue().floatValue();
        float innerRoundedness = 0.0f;
        if (this.innerRoundednessAnimation != null) {
            innerRoundedness = this.innerRoundednessAnimation.getValue().floatValue() / 100.0f;
        }
        float outerRoundedness = 0.0f;
        if (this.outerRoundednessAnimation != null) {
            outerRoundedness = this.outerRoundednessAnimation.getValue().floatValue() / 100.0f;
        }
        float partialPointRadius = 0.0f;
        if (partialPointAmount != 0.0f) {
            partialPointRadius = innerRadius + ((outerRadius - innerRadius) * partialPointAmount);
            x = (float) (partialPointRadius * Math.cos(currentAngle2));
            y = (float) (partialPointRadius * Math.sin(currentAngle2));
            this.path.moveTo(x, y);
            currentAngle = currentAngle2 + ((anglePerPoint * partialPointAmount) / 2.0f);
        } else {
            x = (float) (outerRadius * Math.cos(currentAngle2));
            y = (float) (outerRadius * Math.sin(currentAngle2));
            this.path.moveTo(x, y);
            currentAngle = currentAngle2 + halfAnglePerPoint;
        }
        boolean longSegment = false;
        double numPoints = Math.ceil(points) * 2.0d;
        for (int i = 0; i < numPoints; i++) {
            float radius = longSegment ? outerRadius : innerRadius;
            float dTheta = halfAnglePerPoint;
            if (partialPointRadius != 0.0f && i == numPoints - 2.0d) {
                dTheta = (anglePerPoint * partialPointAmount) / 2.0f;
            }
            if (partialPointRadius != 0.0f && i == numPoints - 1.0d) {
                radius = partialPointRadius;
            }
            float previousX = x;
            float previousY = y;
            x = (float) (radius * Math.cos(currentAngle));
            y = (float) (radius * Math.sin(currentAngle));
            if (innerRoundedness == 0.0f && outerRoundedness == 0.0f) {
                this.path.lineTo(x, y);
            } else {
                float cp1Theta = (float) (Math.atan2(previousY, previousX) - 1.5707963267948966d);
                float cp1Dx = (float) Math.cos(cp1Theta);
                float cp1Dy = (float) Math.sin(cp1Theta);
                float cp2Theta = (float) (Math.atan2(y, x) - 1.5707963267948966d);
                float cp2Dx = (float) Math.cos(cp2Theta);
                float cp2Dy = (float) Math.sin(cp2Theta);
                float cp1Roundedness = longSegment ? innerRoundedness : outerRoundedness;
                float cp2Roundedness = longSegment ? outerRoundedness : innerRoundedness;
                float cp1Radius = longSegment ? innerRadius : outerRadius;
                float cp2Radius = longSegment ? outerRadius : innerRadius;
                float cp1x = cp1Radius * cp1Roundedness * POLYSTAR_MAGIC_NUMBER * cp1Dx;
                float cp1y = cp1Radius * cp1Roundedness * POLYSTAR_MAGIC_NUMBER * cp1Dy;
                float cp2x = cp2Radius * cp2Roundedness * POLYSTAR_MAGIC_NUMBER * cp2Dx;
                float cp2y = cp2Radius * cp2Roundedness * POLYSTAR_MAGIC_NUMBER * cp2Dy;
                if (partialPointAmount != 0.0f) {
                    if (i == 0) {
                        cp1x *= partialPointAmount;
                        cp1y *= partialPointAmount;
                    } else if (i == numPoints - 1.0d) {
                        cp2x *= partialPointAmount;
                        cp2y *= partialPointAmount;
                    }
                }
                this.path.cubicTo(previousX - cp1x, previousY - cp1y, x + cp2x, y + cp2y, x, y);
            }
            currentAngle += dTheta;
            longSegment = !longSegment;
        }
        PointF position = this.positionAnimation.getValue();
        this.path.offset(position.x, position.y);
        this.path.close();
    }

    private void createPolygonPath() {
        int points = (int) Math.floor(this.pointsAnimation.getValue().floatValue());
        double currentAngle = Math.toRadians((this.rotationAnimation == null ? 0.0d : this.rotationAnimation.getValue().floatValue()) - 90.0d);
        float anglePerPoint = (float) (6.283185307179586d / points);
        float roundedness = this.outerRoundednessAnimation.getValue().floatValue() / 100.0f;
        float radius = this.outerRadiusAnimation.getValue().floatValue();
        float x = (float) (radius * Math.cos(currentAngle));
        float y = (float) (radius * Math.sin(currentAngle));
        this.path.moveTo(x, y);
        double currentAngle2 = currentAngle + anglePerPoint;
        double numPoints = Math.ceil(points);
        for (int i = 0; i < numPoints; i++) {
            float previousX = x;
            float previousY = y;
            x = (float) (radius * Math.cos(currentAngle2));
            y = (float) (radius * Math.sin(currentAngle2));
            if (roundedness != 0.0f) {
                float cp1Theta = (float) (Math.atan2(previousY, previousX) - 1.5707963267948966d);
                float cp1Dx = (float) Math.cos(cp1Theta);
                float cp1Dy = (float) Math.sin(cp1Theta);
                float cp2Theta = (float) (Math.atan2(y, x) - 1.5707963267948966d);
                float cp2Dx = (float) Math.cos(cp2Theta);
                float cp2Dy = (float) Math.sin(cp2Theta);
                float cp1x = radius * roundedness * POLYGON_MAGIC_NUMBER * cp1Dx;
                float cp1y = radius * roundedness * POLYGON_MAGIC_NUMBER * cp1Dy;
                float cp2x = radius * roundedness * POLYGON_MAGIC_NUMBER * cp2Dx;
                float cp2y = radius * roundedness * POLYGON_MAGIC_NUMBER * cp2Dy;
                this.path.cubicTo(previousX - cp1x, previousY - cp1y, x + cp2x, y + cp2y, x, y);
            } else {
                this.path.lineTo(x, y);
            }
            currentAngle2 += anglePerPoint;
        }
        PointF position = this.positionAnimation.getValue();
        this.path.offset(position.x, position.y);
        this.path.close();
    }

    @Override // com.airbnb.lottie.model.KeyPathElement
    public void resolveKeyPath(KeyPath keyPath, int depth, List<KeyPath> accumulator, KeyPath currentPartialKeyPath) {
        MiscUtils.resolveKeyPath(keyPath, depth, accumulator, currentPartialKeyPath, this);
    }

    @Override // com.airbnb.lottie.model.KeyPathElement
    public <T> void addValueCallback(T property, @Nullable LottieValueCallback<T> callback) {
        if (property == LottieProperty.POLYSTAR_POINTS) {
            this.pointsAnimation.setValueCallback(callback);
            return;
        }
        if (property == LottieProperty.POLYSTAR_ROTATION) {
            this.rotationAnimation.setValueCallback(callback);
            return;
        }
        if (property == LottieProperty.POSITION) {
            this.positionAnimation.setValueCallback(callback);
            return;
        }
        if (property == LottieProperty.POLYSTAR_INNER_RADIUS && this.innerRadiusAnimation != null) {
            this.innerRadiusAnimation.setValueCallback(callback);
            return;
        }
        if (property == LottieProperty.POLYSTAR_OUTER_RADIUS) {
            this.outerRadiusAnimation.setValueCallback(callback);
            return;
        }
        if (property == LottieProperty.POLYSTAR_INNER_ROUNDEDNESS && this.innerRoundednessAnimation != null) {
            this.innerRoundednessAnimation.setValueCallback(callback);
        } else if (property == LottieProperty.POLYSTAR_OUTER_ROUNDEDNESS) {
            this.outerRoundednessAnimation.setValueCallback(callback);
        }
    }
}
