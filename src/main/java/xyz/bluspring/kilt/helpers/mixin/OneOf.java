// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.injection.selectors.ElementNode;
import org.spongepowered.asm.mixin.injection.selectors.ISelectorContext;
import org.spongepowered.asm.mixin.injection.selectors.ITargetSelector;
import org.spongepowered.asm.mixin.injection.selectors.ITargetSelectorByName;
import org.spongepowered.asm.mixin.injection.selectors.ITargetSelectorDynamic;
import org.spongepowered.asm.mixin.injection.selectors.ITargetSelectorDynamic.SelectorId;
import org.spongepowered.asm.mixin.injection.selectors.MatchResult;
import org.spongepowered.asm.mixin.transformer.MixinTargetContext;

/**
 * The name of a field or method that is called differently in each of the classes a mixin changes, as in
 * {@code @Vilt:OneOf(field_4324,field_4337)}. What has the same name in several classes of Minecraft can have a name of its own in each
 * of them once it is converted, and an {@code @Accessor} or {@code @Invoker} takes only one.
 *
 * @param name the first of the names that the class has
 */
@SelectorId(namespace = "Vilt", value = "OneOf")
public record OneOf(String name) implements ITargetSelectorDynamic, ITargetSelectorByName {
    /** Mixin calls this for each class that the mixin changes. */
    public static OneOf parse(String names, ISelectorContext context) {
        ClassNode target = ((MixinTargetContext) context.getMixin()).getTargetClassNode();
        String[] each = names.split(",");
        for (String name : each) {
            if (target.fields.stream().anyMatch(field -> field.name.equals(name)) || target.methods.stream().anyMatch(method -> method.name.equals(name)))
                return new OneOf(name);
        }

        return new OneOf(each[0]);
    }

    @Override
    public String getName() {
        return this.name;
    }

    @Override
    public String getOwner() {
        return null;
    }

    @Override
    public String getDesc() {
        return null;
    }

    @Override
    public String toDescriptor() {
        return this.name;
    }

    @Override
    public MatchResult matches(String owner, String name, String desc) {
        return this.name.equals(name) ? MatchResult.EXACT_MATCH : MatchResult.NONE;
    }

    @Override
    public <T> MatchResult match(ElementNode<T> node) {
        return node == null ? MatchResult.NONE : this.matches(node.getOwner(), node.getName(), node.getDesc());
    }

    @Override
    public ITargetSelector next() {
        return null;
    }

    @Override
    public ITargetSelector configure(Configure request, String... args) {
        return this;
    }

    @Override
    public ITargetSelector validate() {
        return this;
    }

    @Override
    public ITargetSelector attach(ISelectorContext context) {
        return this;
    }

    @Override
    public int getMinMatchCount() {
        return 0;
    }

    @Override
    public int getMaxMatchCount() {
        return Integer.MAX_VALUE;
    }
}
