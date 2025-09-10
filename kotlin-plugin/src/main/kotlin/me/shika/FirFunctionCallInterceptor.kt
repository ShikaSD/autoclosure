package me.shika

import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.descriptors.EffectiveVisibility
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.fir.FirFunctionTarget
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.EmptyDeprecationsProvider
import org.jetbrains.kotlin.fir.declarations.FirDeclarationOrigin
import org.jetbrains.kotlin.fir.declarations.FirResolvePhase
import org.jetbrains.kotlin.fir.declarations.FirValueParameter
import org.jetbrains.kotlin.fir.declarations.InlineStatus
import org.jetbrains.kotlin.fir.declarations.builder.buildAnonymousFunction
import org.jetbrains.kotlin.fir.declarations.hasAnnotation
import org.jetbrains.kotlin.fir.declarations.impl.FirResolvedDeclarationStatusImpl
import org.jetbrains.kotlin.fir.expressions.FirExpression
import org.jetbrains.kotlin.fir.expressions.FirFunctionCall
import org.jetbrains.kotlin.fir.expressions.buildResolvedArgumentList
import org.jetbrains.kotlin.fir.expressions.builder.buildAnonymousFunctionExpression
import org.jetbrains.kotlin.fir.expressions.builder.buildArgumentList
import org.jetbrains.kotlin.fir.expressions.builder.buildBlock
import org.jetbrains.kotlin.fir.expressions.builder.buildReturnExpression
import org.jetbrains.kotlin.fir.expressions.impl.FirResolvedArgumentList
import org.jetbrains.kotlin.fir.extensions.FirExtensionApiInternals
import org.jetbrains.kotlin.fir.extensions.FirFunctionCallRefinementExtension
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.references.builder.buildResolvedNamedReference
import org.jetbrains.kotlin.fir.render
import org.jetbrains.kotlin.fir.resolve.calls.candidate.CallInfo
import org.jetbrains.kotlin.fir.symbols.impl.FirAnonymousFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.types.builder.buildResolvedTypeRef
import org.jetbrains.kotlin.fir.types.coneType
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.fir.types.isSomeFunctionType
import org.jetbrains.kotlin.fir.types.resolvedType
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.StandardClassIds

@OptIn(FirExtensionApiInternals::class)
class FirFunctionCallInterceptor(session: FirSession) : FirFunctionCallRefinementExtension(session) {
    private val autoclosureClassId = ClassId(FqName("me.shika.autoclosure"), Name.identifier("autoclosure"))

    private object PluginKey : GeneratedDeclarationKey()

    override fun intercept(
        callInfo: CallInfo,
        symbol: FirNamedFunctionSymbol,
    ): CallReturnType? {
        if (symbol.valueParameterSymbols.any { it.hasAnnotation(autoclosureClassId, session) }) {
            return CallReturnType(symbol.resolvedReturnTypeRef)
        }
        return null
    }

    override fun transform(call: FirFunctionCall, originalSymbol: FirNamedFunctionSymbol): FirFunctionCall {
        val argumentList = call.argumentList as FirResolvedArgumentList

        // Replace error argument list
        val autoclosured = argumentList.autoclosuredArguments()
        call.replaceArgumentList(
            buildResolvedArgumentList(
                original = buildArgumentList {
                    arguments += autoclosured
                    source = argumentList.source
                },
                mapping = LinkedHashMap<FirExpression, FirValueParameter>().also { map ->
                    argumentList.arguments.zip(autoclosured).forEach { (old, new) ->
                        map[new] = argumentList.mapping[old] ?: error("Expected a parameter for ${old.render()}")
                    }
                }
            )
        )

        // Replace error callee reference
        call.replaceCalleeReference(buildResolvedNamedReference {
            name = originalSymbol.name
            resolvedSymbol = originalSymbol
            source = call.source
        })

        return call
    }

    private fun FirResolvedArgumentList.autoclosuredArguments(): List<FirExpression> {
        return arguments.map { arg ->
            if (arg.resolvedType.isSomeFunctionType(session)) return@map arg

            val p = mapping[arg] ?: return@map arg
            if (!p.hasAnnotation(autoclosureClassId, session)) return@map arg
            val paramType = p.returnTypeRef.coneType

            buildAnonymousFunctionExpression {
                val returnType = arg.resolvedType // consider extracting from p as alternative
                source = arg.source
                val returnTarget = FirFunctionTarget("autoclosure", isLambda = true)
                anonymousFunction = buildAnonymousFunction {
                    resolvePhase = FirResolvePhase.BODY_RESOLVE
                    moduleData = session.moduleData
                    origin = FirDeclarationOrigin.Plugin(PluginKey)
                    status = FirResolvedDeclarationStatusImpl(
                        Visibilities.Local,
                        Modality.FINAL,
                        EffectiveVisibility.Local
                    )
                    deprecationsProvider = EmptyDeprecationsProvider
                    returnTypeRef = buildResolvedTypeRef {
                        coneType = returnType
                    }
                    body = buildBlock {
                        source = arg.source
                        coneTypeOrNull = returnType
                        statements += buildReturnExpression {
                            result = arg
                            target = returnTarget
                        }
                    }
                    symbol = FirAnonymousFunctionSymbol()
                    isLambda = true
                    hasExplicitParameterList = false
                    typeRef = buildResolvedTypeRef {
                        coneType = StandardClassIds.FunctionN(0).constructClassLikeType(
                            typeArguments = arrayOf(returnType)
                        )
                    }
                    inlineStatus = InlineStatus.Unknown
                }.also {
                    returnTarget.bind(it)
                }
            }
        }
    }
}
