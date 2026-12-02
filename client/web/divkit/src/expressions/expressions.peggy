{{
    import { toBigInt } from './bigint';

    function buildConditionalExpression(expr, tail) {
        if (tail && tail[3] && tail[7]) {
            return {type: 'ConditionalExpression', test: expr, consequent: tail[3], alternate: tail[7]};
        }

        return expr;
    }

    function buildTryExpression(expr, tail) {
        if (tail && tail[3]) {
            return {type: 'TryExpression', test: expr, alternate: tail[3]};
        }

        return expr;
    }

    function buildBinaryExpression(head, tail) {
        if (!tail.length) {
            return head;
        }

        return tail.reduce((result, element) => {
            return {
                type: 'BinaryExpression',
                operator: element[1],
                left: result,
                right: element[3]
            };
        }, head);
    }

    function buildLogicalExpression(head, tail) {
        if (!tail.length) {
            return head;
        }

        return tail.reduce((result, element) => {
            return {
                type: 'LogicalExpression',
                operator: element[1],
                left: result,
                right: element[3]
            };
        }, head);
    }

    function buildMethodCall(head, tail) {
        if (!tail.length) {
            return head;
        }

        return tail.reduce((result, element) => {
            if (!element[5]) {
                throw new Error('Method expected after .');
            }
            return {
                type: 'MethodExpression',
                object: result,
                method: element[3],
                arguments: element[5][2]
            };
        }, head);
    }

    function buildVariableOrBoolean(txt) {
        if (txt === 'true' || txt === 'false') {
            return {type: 'BooleanLiteral', value: txt === 'true'};
        }

        return {type: 'Variable', id: {type: 'Identifier', name: txt}};
    }

    function buildString(list) {
        if (list.every(it => typeof it === 'string')) {
            return {type: 'StringLiteral', value: list.join('')};
        }
        let res = list.reduce((result, element) => {
            if (typeof element === 'string' && typeof result[result.length - 1] === 'string') {
                result[result.length - 1] += element;
            } else {
                result.push(element);
            }
            return result;
        }, []).reduce((result, element) => {
            if (typeof element === 'string') {
                result.quasis.push({type: 'StringLiteral', value: element});
            } else {
                if (result.quasis.length === result.expressions.length) {
                    result.quasis.push({type: 'StringLiteral', value: ''});
                }
                result.expressions.push(element);
            }
            return result;
        }, {
            type: 'TemplateLiteral',
            quasis: [],
            expressions: []
        });

        if (res.quasis.length === res.expressions.length) {
            res.quasis.push({type: 'StringLiteral', value: ''});
        }

        return res;
    }

    function convertToInt64(str) {
        try {
            return toBigInt(str);
        } catch (_err) {
            throw new Error(`Value ${str} can't be converted to Integer type.`);
        }
    }

    function escapeChar(char) {
        if (char === "'" || char === '\\') {
            return char;
        }
        throw new Error('Incorrect string escape');
    }
}}

start
    = _ expr:Expression _ { return expr; }

JsonStringContents
    = list:JsonStringChar* { return buildString(list); }

JsonStringChar
    = '@{' _ expr:Expression _ '}' { return expr; }
    / '@{}' { return ''; }
    / !( '\\' / '@{' ) . { return text(); }
    / '@{' [^}]+ '}' { throw new Error("Error tokenizing '" + input + "'."); }
    / '@{' { throw new Error("Error tokenizing '" + input + "'."); }
    / '\\' str:'@{' { return str; }
    / '\\' char:. { return escapeChar(char); }
    / '\\' { throw new Error("Error tokenizing '" + input + "'."); }

Expression
    = expr:Or tail:(_ '?' _ Expression _ ':' _ Expression)?
        { return buildConditionalExpression(expr, tail); }

Or
    = head:And tail:( _ '||' _ And )*
        { return buildLogicalExpression(head, tail); }

And
    = head:Equal tail:( _ '&&' _ Equal )*
        { return buildLogicalExpression(head, tail); }

Equal
    = head:Comparison tail:( _ ( '==' / '!=' ) _  Comparison )*
        { return buildBinaryExpression(head, tail); }

Comparison
    = head:Try tail:( _ ( '>=' / '>' / '<=' / '<' ) _  Try )*
        { return buildBinaryExpression(head, tail); }

Try
    = expr:Sum tail:(_ '!:' _ Sum)?
        { return buildTryExpression(expr, tail); }

Sum
    = head:Factor tail:( _ ( '+' / '-' ) _  Factor )*
        { return buildBinaryExpression(head, tail); }

Factor
    = head:UnaryExpression tail:( _ ( '/' / '*' / '%' ) _  UnaryExpression )*
        { return buildBinaryExpression(head, tail); }

UnaryExpression
    = &('-') val:Number { return val; }
    / &('-') val:Integer { return val; }
    / op:( '!' / '+' / '-' ) _  expr:(DoubleUnaryExpressionCatch / Method)
        { return {type: 'UnaryExpression', operator: op, argument: expr}; }
    / Method

DoubleUnaryExpressionCatch
    = ('+' / '-') { throw new Error("Incorrect unary operator"); }

Method
    = head:Call tail:(_ '.' _ StrictIdentifier _ ('(' _ Arguments _ ')')?)*
        { return buildMethodCall(head, tail); }

Call
    = id:StrictIdentifier _ '(' _ args:Arguments _ ')'
        { return {type: 'CallExpression', callee: id, arguments: args}; }
    / PrimaryExpression

Arguments
    = expr:Expression list:( _ ',' _ @Expression)* { return [expr, ...list]; }
    / _

PrimaryExpression
    = IdentifierOrBoolean
    / String
    / Number
    / Integer
    / '(' _ expr:Expression _ ')' { return expr; }

String "string"
    = "'" str:StringContents "'" {
        if (str.type === 'TemplateLiteral') {
            str.quoted = true;
        }
        return str;
    }

StringContents
    = list:StringChar* { return buildString(list); }

StringChar
    = '@{' _ expr:Expression _ '}' { return expr; }
    / '@{}' { return ''; }
    / !('\\' / "'" / '@{') . { return text(); }
    / '@{' [^'}]+ '}' { throw new Error("Error tokenizing '" + input + "'."); }
    / '@{' { throw new Error("Error tokenizing '" + input + "'."); }
    / '\\' str:'@{' { return str; }
    / '\\' char:. { return escapeChar(char); }
    / '\\' { throw new Error("Error tokenizing '" + input + "'."); }

Integer "integer"
    = '-'? [0-9]+ { return {type: 'IntegerLiteral', value: convertToInt64(text())}; }

Number "number"
    = '-'? [0-9]* '.' [0-9]+ ( ( 'e' / 'E' ) ( '+' / '-' )? [0-9]+ )? { return {type: 'NumberLiteral', value: parseFloat(text())}; }
    / '-'? [0-9]+ ( 'e' / 'E' ) ( '+' / '-' )? [0-9]+ { return {type: 'NumberLiteral', value: parseFloat(text())}; }

IdentifierOrBoolean
    = [a-zA-Z_] ([a-zA-Z_0-9]+ / '.' !( _ StrictIdentifier _ '(') )*
        { const txt = text(); if (/\.\./.test(txt) || /\.$/.test(txt)) {throw new Error('Unexpected token: .')} return buildVariableOrBoolean(txt); }

StrictIdentifier
    = [a-zA-Z_][a-zA-Z_0-9]* { return {type: 'Identifier', name: text()}; }

_ "whitespace"
    = [ \t\r\n]*
